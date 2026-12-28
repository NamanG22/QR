package com.railway.qfrds;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Assembles UTS {@code $...^} and PRS {@code SOH...ETX} frames from serial byte chunks.
 * Bytes outside a frame (including leftover CR/LF) are discarded.
 * <p>
 * A frame is collected as raw bytes and turned into text only once it is complete. UTS frames
 * are UTF-8, so Hindi station names survive even when a letter is split across two reads (the
 * frame markers are ASCII and never occur inside a UTF-8 letter). PRS frames are read one byte
 * per character, as before.
 * </p>
 */
final class SerialLineFramer {

    private enum Mode { NONE, UTS, PRS }

    private static final int MAX_FRAME_BYTES = 4096;

    private final ByteArrayOutputStream pending = new ByteArrayOutputStream(256);
    private Mode mode = Mode.NONE;

    synchronized List<String> takeLinesFromChunk(byte[] data, int length) {
        List<String> frames = new ArrayList<>();
        for (int i = 0; i < length; i++) {
            byte b = data[i];
            if (mode == Mode.NONE) {
                if (b == PrsFrame.SOH) {
                    mode = Mode.PRS;
                    pending.reset();
                    pending.write(b);
                } else if (b == CommandFrame.SOT) {
                    mode = Mode.UTS;
                    pending.reset();
                    pending.write(b);
                }
                continue;
            }
            pending.write(b);
            boolean complete = (mode == Mode.UTS && b == CommandFrame.EOT)
                    || (mode == Mode.PRS && b == PrsFrame.ETX);
            if (complete) {
                frames.add(pending.toString(mode == Mode.UTS ? StandardCharsets.UTF_8 : StandardCharsets.ISO_8859_1));
                pending.reset();
                mode = Mode.NONE;
            } else if (pending.size() > MAX_FRAME_BYTES) {
                pending.reset();
                mode = Mode.NONE;
            }
        }
        return frames;
    }

    synchronized void reset() {
        pending.reset();
        mode = Mode.NONE;
    }
}
