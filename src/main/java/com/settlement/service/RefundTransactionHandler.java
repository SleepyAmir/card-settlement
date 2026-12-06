package com.settlement.service;

import java.util.Objects;

import org.springframework.stereotype.Component;

import com.settlement.entity.Account;
import com.settlement.entity.AppliedPurchase;
import com.settlement.entity.RejectionReason;
import com.settlement.entity.SettlementTransaction;
import com.settlement.entity.TransactionType;

/**
 * A refund gives money back but never gives the purchase fee back. It must point at an
 * applied purchase of the very same account, it must still be inside the optional refund
 * window of the run, and it may not exceed what is still refundable.
 *
 * <p>The three checks run in that exact order, so a refund that is both late and too
 * large is reported as {@code out_of_window}, and a rejected refund never touches the
 * remaining amount of its purchase.</p>
 */
@Component
public class RefundTransactionHandler implements TransactionHandler {

    @Override
    public TransactionType supportedType() {
        return TransactionType.REFUND;
    }

    @Override
    public TransactionOutcome handle(SettlementTransaction transaction, Account account,
                                     SettlementContext context) {
        AppliedPurchase original = resolveOriginal(transaction, context);
        if (original == null) {
            return TransactionOutcome.rejected(RejectionReason.UNKNOWN_ORIGINAL);
        }
        if (!context.refundWindow().allows(original.instant(), transaction.instant())) {
            return TransactionOutcome.rejected(RejectionReason.OUT_OF_WINDOW);
        }
        if (transaction.amount() > original.remainingRefundable()) {
            return TransactionOutcome.rejected(RejectionReason.REFUND_EXCEEDS);
        }
        original.recordRefund(transaction.amount());
        account.credit(transaction.amount());
        context.addRefund(transaction.amount());
        return TransactionOutcome.appliedWithoutFee();
    }

    private AppliedPurchase resolveOriginal(SettlementTransaction transaction, SettlementContext context) {
        String originalTxId = transaction.originalTxId();
        if (originalTxId == null) {
            return null;
        }
        AppliedPurchase original = context.ledger().findAppliedPurchase(originalTxId).orElse(null);
        if (original == null) {
            return null;
        }
        if (!Objects.equals(original.accountId(), transaction.accountId())) {
            return null;
        }
        return original;
    }
}
