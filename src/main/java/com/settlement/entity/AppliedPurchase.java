package com.settlement.entity;

import java.time.Instant;

/**
 * An applied purchase that refunds may point at. It remembers how much of itself has
 * already been refunded so partial refunds cannot exceed the purchase amount.
 */
public final class AppliedPurchase {

    private final String txId;
    private final String accountId;
    private final long amount;
    private final Instant instant;

    private long refundedAmount;

    public AppliedPurchase(String txId, String accountId, long amount, Instant instant) {
        this.txId = txId;
        this.accountId = accountId;
        this.amount = amount;
        this.instant = instant;
        this.refundedAmount = 0L;
    }

    public String txId() {
        return txId;
    }

    public String accountId() {
        return accountId;
    }

    public long amount() {
        return amount;
    }

    public Instant instant() {
        return instant;
    }

    public long refundedAmount() {
        return refundedAmount;
    }

    /** How much of this purchase may still be refunded. */
    public long remainingRefundable() {
        return this.amount - this.refundedAmount;
    }

    /** Books a refund against this purchase. Callers validate the amount first. */
    public void recordRefund(long refundAmount) {
        this.refundedAmount += refundAmount;
    }
}
