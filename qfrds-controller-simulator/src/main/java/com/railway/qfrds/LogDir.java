package com.railway.qfrds;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Folder for all display logs ({@code cris-YYYY-MM-DD.log}, {@code serial.log}, {@code startup.log}).
 * <p>
 * When the app runs from the project (e.g. {@code mvn javafx:run}), logs go to {@code logs/} at the
 * project root, so they can be committed and pushed for review. Otherwise (e.g. the packaged
 * QFRDS.exe) they go to {@code %LOCALAPPDATA%\QFRDS\}, or {@code ~/.qfrds/logs/} off Windows.
 * </p>
 */
final class LogDir {

    private static volatile Path cached;

    private LogDir() {
    }

    static Path get() {
        Path dir = cached;
        if (dir == null) {
            dir = resolve();
            cached = dir;
        }
        return dir;
    }

    private static Path resolve() {
        try {
            // Walk up from the working folder to the project root (the folder holding .git).
            Path p = Path.of(System.getProperty("user.dir", "")).toAbsolutePath();
            for (; p != null; p = p.getParent()) {
                if (Files.exists(p.resolve(".git"))) {
                    return p.resolve("logs");
                }
            }
        } catch (RuntimeException ignored) {
            // Fall back below.
        }
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Path.of(localAppData, "QFRDS");
        }
        return Path.of(System.getProperty("user.home"), ".qfrds", "logs");
    }
}
