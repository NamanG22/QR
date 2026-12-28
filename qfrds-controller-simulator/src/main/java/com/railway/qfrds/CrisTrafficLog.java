package com.railway.qfrds;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Full capture of everything received from (and sent to) the CRIS terminal, plus every
 * controller log line, in a daily file: {@code <log dir>/cris-YYYY-MM-DD.log}.
 * <p>
 * Same folder as {@code serial.log}: {@code %LOCALAPPDATA%\QFRDS\} on Windows, otherwise
 * {@code ~/.qfrds/logs/}.
 * <p>
 * Purely additive and best-effort: callers only enqueue, a daemon thread does the disk I/O,
 * and no method ever throws, so the serial read loop and the display are never slowed down or
 * broken by logging. Nothing is truncated: raw byte chunks are logged as hex and as escaped
 * text, and each assembled frame is logged in full.
 */
final class CrisTrafficLog {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
            .withZone(ZoneId.systemDefault());
    private static final int QUEUE_CAPACITY = 50_000;

    private static final BlockingQueue<String> QUEUE = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private static final AtomicLong DROPPED = new AtomicLong();

    static {
        try {
            Thread writer = new Thread(CrisTrafficLog::writerLoop, "qfrds-cris-log");
            writer.setDaemon(true);
            writer.start();
        } catch (Throwable ignored) {
            // Logging must never affect the app.
        }
    }

    private CrisTrafficLog() {
    }

    /** Raw bytes exactly as read from the serial port, before any framing. */
    static void rawRx(String portName, byte[] data, int length) {
        try {
            int n = Math.max(0, Math.min(length, data == null ? 0 : data.length));
            enqueue("RAW-RX " + portName + " " + n + " bytes | hex: " + hex(data, n)
                    + " | text: " + escape(data, n));
        } catch (Throwable ignored) {
            // Best-effort only.
        }
    }

    /** One complete UTS {@code $...^} or PRS {@code SOH...ETX} frame, untruncated. */
    static void frameRx(String portName, String frame) {
        try {
            // The bytes as received: UTS frames are UTF-8 (Hindi names), PRS frames one byte per character.
            boolean prs = frame != null && !frame.isEmpty() && frame.charAt(0) == PrsFrame.SOH;
            byte[] bytes = frame == null ? new byte[0]
                    : frame.getBytes(prs ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_8);
            enqueue("FRAME-RX " + portName + " " + bytes.length + " bytes | text: " + escape(bytes, bytes.length)
                    + " | hex: " + hex(bytes, bytes.length));
        } catch (Throwable ignored) {
            // Best-effort only.
        }
    }

    /** Bytes written back to CRIS (e.g. PRS 110 ping reply). */
    static void tx(String portName, byte[] data, int written) {
        try {
            int n = data == null ? 0 : data.length;
            enqueue("TX " + portName + " " + n + " bytes (written=" + written + ") | hex: " + hex(data, n)
                    + " | text: " + escape(data, n));
        } catch (Throwable ignored) {
            // Best-effort only.
        }
    }

    /** Serial diagnostics (same messages as {@code serial.log}). */
    static void diag(String message) {
        try {
            enqueue("DIAG " + message);
        } catch (Throwable ignored) {
            // Best-effort only.
        }
    }

    /** Controller log line (same text as the controller status window). */
    static void app(String line) {
        try {
            enqueue("APP " + line);
        } catch (Throwable ignored) {
            // Best-effort only.
        }
    }

    private static void enqueue(String message) {
        String line = TS.format(Instant.now()) + " " + message;
        if (!QUEUE.offer(line)) {
            DROPPED.incrementAndGet();
        }
    }

    private static void writerLoop() {
        BufferedWriter out = null;
        LocalDate openDate = null;
        while (true) {
            try {
                String line = QUEUE.poll(1, TimeUnit.SECONDS);
                if (line == null) {
                    continue;
                }
                LocalDate today = LocalDate.now();
                if (out == null || !today.equals(openDate)) {
                    closeQuietly(out);
                    out = open(today);
                    openDate = today;
                }
                long dropped = DROPPED.getAndSet(0);
                if (dropped > 0) {
                    out.write(TS.format(Instant.now()) + " WARN " + dropped
                            + " log entries dropped (queue full)");
                    out.newLine();
                }
                out.write(line);
                out.newLine();
                // Drain what is already queued, then flush so data survives a crash or power loss.
                String next;
                while ((next = QUEUE.poll()) != null) {
                    out.write(next);
                    out.newLine();
                }
                out.flush();
            } catch (InterruptedException ex) {
                closeQuietly(out);
                return;
            } catch (Throwable t) {
                // Disk full, folder removed, etc. Reopen on the next entry.
                closeQuietly(out);
                out = null;
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ex) {
                    return;
                }
            }
        }
    }

    private static BufferedWriter open(LocalDate date) throws IOException {
        Path dir = resolveLogDir();
        Files.createDirectories(dir);
        Path file = dir.resolve("cris-" + date + ".log");
        return Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static void closeQuietly(BufferedWriter out) {
        if (out == null) {
            return;
        }
        try {
            out.flush();
            out.close();
        } catch (IOException ignored) {
            // Best-effort only.
        }
    }

    private static Path resolveLogDir() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Path.of(localAppData, "QFRDS");
        }
        return Path.of(System.getProperty("user.home"), ".qfrds", "logs");
    }

    private static String hex(byte[] data, int n) {
        if (data == null || n <= 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder(n * 3);
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(String.format("%02X", data[i] & 0xFF));
        }
        return sb.toString();
    }

    /** Printable ASCII as-is; control/non-ASCII bytes as {@code <SOH>}, {@code <0x..>} etc. */
    private static String escape(byte[] data, int n) {
        if (data == null || n <= 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder(n + 16);
        for (int i = 0; i < n; i++) {
            int b = data[i] & 0xFF;
            switch (b) {
                case 0x01 -> sb.append("<SOH>");
                case 0x02 -> sb.append("<STX>");
                case 0x03 -> sb.append("<ETX>");
                case 0x04 -> sb.append("<EOT>");
                case 0x0A -> sb.append("<LF>");
                case 0x0D -> sb.append("<CR>");
                default -> {
                    if (b >= 0x20 && b < 0x7F) {
                        sb.append((char) b);
                    } else {
                        sb.append(String.format("<0x%02X>", b));
                    }
                }
            }
        }
        return sb.toString();
    }
}
