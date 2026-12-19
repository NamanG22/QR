package com.railway.qfrds;

import java.util.Optional;

/**
 * Cancellation refund (command 14): {@code CANC} + {@code RFND} + amount.
 * The amount is normally zero-padded to 5 digits ({@code CANCRFND00790}); an unpadded amount
 * ({@code CANCRFND790}) and colons between the parts are also accepted.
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

    /** Amount without leading zeros, e.g. {@code 790}. */
    public String getAmount() {
        return String.valueOf(Integer.parseInt(amount));
    }

    public String pack() {
        return code + type + amount;
    }

    public static Optional<CancellationRefund> unpack(String data) {
        if (data == null) {
            return Optional.empty();
        }
        String compact = data.replace(":", "").replace(" ", "");
        if (compact.length() < 9 || compact.length() > 13) {
            return Optional.empty();
        }
        String code = compact.substring(0, 4);
        String type = compact.substring(4, 8);
        String amount = compact.substring(8);
        if (!CommandSet.REFUND_CODE_VALUE.equals(code)
                || !CommandSet.REFUND_TYPE_VALUE.equals(type)
                || !amount.matches("\\d{1,5}")) {
            return Optional.empty();
        }
        String padded = "0".repeat(CommandSet.REFUND_AMOUNT_DIGITS - amount.length()) + amount;
        return Optional.of(new CancellationRefund(code, type, padded));
    }
}
