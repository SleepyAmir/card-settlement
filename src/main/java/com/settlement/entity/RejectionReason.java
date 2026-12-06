package com.settlement.entity;

import java.util.Arrays;
import java.util.Optional;

/**
 * Why a transaction row was rejected. The code is the machine readable value that
 * ends up in {@code result.json}; the Persian label is used by the HTML report.
 */
public enum RejectionReason {

    DUPLICATE("duplicate", "تکراری"),
    CONFLICT("conflict", "تعارض شناسه"),
    UNKNOWN_ACCOUNT("unknown_account", "حساب ناشناس"),
    INVALID_AMOUNT("invalid_amount", "مبلغ نامعتبر"),
    INSUFFICIENT_FUNDS("insufficient_funds", "موجودی ناکافی"),
    UNKNOWN_ORIGINAL("unknown_original", "خرید مرجع نامعتبر"),
    REFUND_EXCEEDS("refund_exceeds", "بیشتر از مانده خرید"),
    OUT_OF_WINDOW("out_of_window", "خارج از مهلت");

    private final String code;
    private final String persianLabel;

    RejectionReason(String code, String persianLabel) {
        this.code = code;
        this.persianLabel = persianLabel;
    }

    public String code() {
        return code;
    }

    public String persianLabel() {
        return persianLabel;
    }

    public static Optional<RejectionReason> fromCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(reason -> reason.code.equals(code))
                .findFirst();
    }
}
