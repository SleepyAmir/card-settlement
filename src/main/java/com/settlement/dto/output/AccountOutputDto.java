package com.settlement.dto.output;

/** Account state after the run. */
public record AccountOutputDto(
        String accountId,
        long openingBalance,
        long balance,
        long feesPaid) {
}
