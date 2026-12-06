package com.settlement.dto.output;

/** One applied transaction row. */
public record AppliedTxDto(
        String txId,
        String type,
        long amount,
        long fee) {
}
