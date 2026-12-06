package com.settlement.service;

import com.settlement.entity.RejectionReason;

/**
 * What a {@link TransactionHandler} decided for one row: either applied with a fee,
 * or rejected with a reason.
 */
public record TransactionOutcome(boolean applied, long fee, RejectionReason reason) {

    public static TransactionOutcome applied(long fee) {
        return new TransactionOutcome(true, fee, null);
    }

    public static TransactionOutcome appliedWithoutFee() {
        return applied(0L);
    }

    public static TransactionOutcome rejected(RejectionReason reason) {
        return new TransactionOutcome(false, 0L, reason);
    }
}
