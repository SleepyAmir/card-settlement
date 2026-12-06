package com.settlement.repository;

import java.util.List;
import java.util.Optional;

import com.settlement.entity.Account;
import com.settlement.entity.AppliedPurchase;
import com.settlement.entity.SettlementTransaction;

/**
 * Per-run state of a settlement: the accounts, the canonical (first seen) version of
 * every {@code txId}, and the applied purchases refunds may point at.
 *
 * <p>Implementations are created per run by {@link SettlementLedgerRepositoryFactory},
 * so nothing here is shared between runs.</p>
 */
public interface SettlementLedgerRepository {

    void registerAccount(Account account);

    /**
     * @return the account with that id, or {@code null} when the feed has no such account
     */
    Account findAccount(String accountId);

    /** All accounts, ascending by {@code accountId}. */
    List<Account> accountsSorted();

    boolean hasCanonicalTransaction(String txId);

    Optional<SettlementTransaction> findCanonicalTransaction(String txId);

    void registerCanonicalTransaction(SettlementTransaction transaction);

    Optional<AppliedPurchase> findAppliedPurchase(String txId);

    void registerAppliedPurchase(AppliedPurchase purchase);
}
