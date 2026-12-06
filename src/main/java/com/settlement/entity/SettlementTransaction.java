package com.settlement.entity;

import java.time.Instant;
import java.util.Objects;

/**
 * One parsed feed row, ready for processing.
 *
 * <p>Deliberately immutable: the canonical version of a {@code txId} is kept in the
 * ledger and compared with later rows, so a row must never change after parsing.</p>
 */
public record SettlementTransaction(
        String txId,
        TransactionType type,
        String accountId,
        long amount,
        Instant instant,
        String originalTxId) {

    /**
     * Compares the four fields that identify the "same" transaction for dedupe and
     * conflict detection. {@code instant} is NOT part of the identity: a repeat of the
     * same row with a different timestamp is a duplicate, not a conflict.
     */
    public boolean matchesCanonicalFields(SettlementTransaction other) {
        if (other == null) {
            return false;
        }
        return Objects.equals(this.type, other.type)
                && Objects.equals(this.accountId, other.accountId)
                && this.amount == other.amount
                && Objects.equals(this.originalTxId, other.originalTxId);
    }
}
