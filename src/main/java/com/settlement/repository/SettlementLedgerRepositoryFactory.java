package com.settlement.repository;

import org.springframework.stereotype.Component;

/**
 * Hands out a brand new ledger for every settlement run, which keeps runs (and tests)
 * completely independent of each other.
 */
@Component
public class SettlementLedgerRepositoryFactory {

    public SettlementLedgerRepository create() {
        return new InMemorySettlementLedgerRepository();
    }
}
