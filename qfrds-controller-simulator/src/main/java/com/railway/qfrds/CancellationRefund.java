package com.railway.qfrds;

import java.util.Optional;

/**
 * Cancellation refund (command 14): {@code CANC} + {@code RFND} + amount of 1 to 5 digits, run
 * together as in the spec ({@code CANCRFND00790}) or colon-separated with decimals as CRIS sends it
 * ({@code CANC:RFND:0.00}).
 */
public final class CancellationRefund {

    private final String code;
    private final String type;
    private final String amount;

    public CancellationRefund(String code, String type, String amount) {
        this.code = code;
        this.type = type;
        this.amount = amount;
    }

    public String getCode() {
        return code;
    }

    public String getType() {
        return type;
    }

    /** Amount without leading zeros, decimals kept: {@code 00790} is {@code 790}, {@code 0.00} stays {@code 0.00}. */
    public String getAmount() {
        int dot = amount.indexOf('.');
        String whole = dot < 0 ? amount : amount.substring(0, dot);
        return Integer.parseInt(whole) + (dot < 0 ? "" : amount.substring(dot));
    }

    public String pack() {
        return code + type + amount;
    }

    public static Optional<CancellationRefund> unpack(String data) {
        if (data == null) {
            return Optional.empty();
        }
        String compact = data.trim().replace(":", "");
        if (compact.length() < 9) {
            return Optional.empty();
        }
        String code = compact.substring(0, 4);
        String type = compact.substring(4, 8);
        String amount = compact.substring(8);
        if (!CommandSet.REFUND_CODE_VALUE.equals(code)
                || !CommandSet.REFUND_TYPE_VALUE.equals(type)
                || !amount.matches("\\d{1,5}(\\.\\d{1,2})?")) {
            return Optional.empty();
        }
        return Optional.of(new CancellationRefund(code, type, amount));
    }
}
