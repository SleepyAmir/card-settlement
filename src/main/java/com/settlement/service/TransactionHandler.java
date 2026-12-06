package com.settlement.service;

import com.settlement.entity.Account;
import com.settlement.entity.SettlementTransaction;
import com.settlement.entity.TransactionType;

/**
 * Strategy for one transaction type. Adding a new type means adding one implementation
 * and one enum value, the settlement loop stays untouched.
 */
public interface TransactionHandler {

    TransactionType supportedType();

    /**
     * Applies the type specific rules for a row that already passed the common checks.
     * Implementations must not mutate anything when they return a rejection.
     */
    TransactionOutcome handle(SettlementTransaction transaction, Account account, SettlementContext context);
}
