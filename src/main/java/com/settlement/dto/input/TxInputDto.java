package com.settlement.dto.input;

/**
 * One raw transaction row of the input feed. {@code at} is kept as text and
 * {@code originalTxId} is only meaningful for refunds.
 */
public record TxInputDto(
        String txId,
        String type,
        String accountId,
        long amount,
        String at,
        String originalTxId) {
}
