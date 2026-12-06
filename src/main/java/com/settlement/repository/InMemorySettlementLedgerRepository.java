package com.settlement.repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.settlement.entity.Account;
import com.settlement.entity.AppliedPurchase;
import com.settlement.entity.SettlementTransaction;

/**
 * Plain heap based ledger. One instance per settlement run; no static state.
 */
public class InMemorySettlementLedgerRepository implements SettlementLedgerRepository {

    private static final Comparator<String> ACCOUNT_ID_ORDER =
            Comparator.nullsFirst(Comparator.naturalOrder());

    private final Map<String, Account> accounts = new HashMap<>();
    private final Map<String, SettlementTransaction> canonicalTransactions = new HashMap<>();
    private final Map<String, AppliedPurchase> appliedPurchases = new HashMap<>();

    @Override
    public void registerAccount(Account account) {
        this.accounts.put(account.accountId(), account);
    }

    @Override
    public Account findAccount(String accountId) {
        return this.accounts.get(accountId);
    }

    @Override
    public List<Account> accountsSorted() {
        List<Account> sorted = new ArrayList<>(this.accounts.values());
        sorted.sort(Comparator.comparing(Account::accountId, ACCOUNT_ID_ORDER));
        return sorted;
    }

    @Override
    public boolean hasCanonicalTransaction(String txId) {
        return this.canonicalTransactions.containsKey(txId);
    }

    @Override
    public Optional<SettlementTransaction> findCanonicalTransaction(String txId) {
        return Optional.ofNullable(this.canonicalTransactions.get(txId));
    }

    @Override
    public void registerCanonicalTransaction(SettlementTransaction transaction) {
        this.canonicalTransactions.put(transaction.txId(), transaction);
    }

    @Override
    public Optional<AppliedPurchase> findAppliedPurchase(String txId) {
        return Optional.ofNullable(this.appliedPurchases.get(txId));
    }

    @Override
    public void registerAppliedPurchase(AppliedPurchase purchase) {
        this.appliedPurchases.put(purchase.txId(), purchase);
    }
}
