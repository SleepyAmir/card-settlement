package com.settlement.service;

import org.springframework.stereotype.Component;

import com.settlement.entity.Account;
import com.settlement.entity.SettlementTransaction;
import com.settlement.entity.TransactionType;

/**
 * A topup only adds money to the account; it never costs a fee.
 */
@Component
public class TopupTransactionHandler implements TransactionHandler {

    @Override
    public TransactionType supportedType() {
        return TransactionType.TOPUP;
    }

    @Override
    public TransactionOutcome handle(SettlementTransaction transaction, Account account,
                                     SettlementContext context) {
        account.credit(transaction.amount());
        context.addTopup(transaction.amount());
        return TransactionOutcome.appliedWithoutFee();
    }
}
