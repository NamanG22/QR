package com.railway.qfrds;

import java.util.Optional;
import java.util.regex.Pattern;

/** Variable-length fare payload: 1–5 digits, optionally with decimals as CRIS sends them (e.g. {@code 0.00}). */
public final class FareField {

    private static final Pattern DIGITS = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");

    private FareField() {
    }

    public static Optional<String> pack(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        if (!DIGITS.matcher(trimmed).matches()) {
            return Optional.empty();
        }
        return Optional.of(trimmed);
    }

    public static Optional<String> unpack(String data) {
        return pack(data);
    }
}
