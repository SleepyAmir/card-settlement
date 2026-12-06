package com.settlement.service;

import org.springframework.stereotype.Component;

import com.settlement.entity.Account;
import com.settlement.entity.AppliedPurchase;
import com.settlement.entity.RejectionReason;
import com.settlement.entity.SettlementTransaction;
import com.settlement.entity.TransactionType;

/**
 * A purchase costs its amount plus the fee. A balance that is exactly
 * {@code amount + fee} is still enough.
 */
@Component
public class PurchaseTransactionHandler implements TransactionHandler {

    @Override
    public TransactionType supportedType() {
        return TransactionType.PURCHASE;
    }

    @Override
    public TransactionOutcome handle(SettlementTransaction transaction, Account account,
                                     SettlementContext context) {
        long fee = context.calculateFee(transaction.amount());
        long required = transaction.amount() + fee;
        if (account.balance() < required) {
            return TransactionOutcome.rejected(RejectionReason.INSUFFICIENT_FUNDS);
        }
        account.debitWithFee(transaction.amount(), fee);
        context.addCollectedFee(fee);
        context.addPurchase(transaction.amount());
        context.ledger().registerAppliedPurchase(new AppliedPurchase(
                transaction.txId(),
                transaction.accountId(),
                transaction.amount(),
                transaction.instant()));
        return TransactionOutcome.applied(fee);
    }
}
