package com.settlement.entity;

import java.util.Arrays;
import java.util.Optional;

/**
 * The transaction kinds the settlement engine understands in Phase 1.
 */
public enum TransactionType {

    TOPUP("topup"),
    PURCHASE("purchase"),
    REFUND("refund");

    private final String code;

    TransactionType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    /**
     * Looks up a type by its feed code (case sensitive, as written in the feed).
     *
     * @param code the raw {@code type} field of an input row, may be {@code null}
     * @return the matching type, or an empty optional when the code is unknown
     */
    public static Optional<TransactionType> fromCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(type -> type.code.equals(code))
                .findFirst();
    }
}
