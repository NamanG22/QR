package com.railway.qfrds;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Assembles UTS {@code $...^} and PRS {@code SOH...ETX} frames from serial byte chunks.
 * Bytes outside a frame (including leftover CR/LF) are discarded.
 * <p>
 * Frames are collected as raw bytes and decoded as UTF-8 only once complete, so multi-byte
 * characters (Hindi station names) survive being split across reads. The frame markers are
 * all ASCII and can never appear inside a UTF-8 multi-byte sequence.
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
                frames.add(pending.toString(StandardCharsets.UTF_8));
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
