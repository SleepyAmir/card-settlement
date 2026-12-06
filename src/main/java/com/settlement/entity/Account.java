package com.settlement.entity;

/**
 * A single account during one settlement run. The opening balance never changes;
 * {@link #balance()} and {@link #feesPaid()} move as transactions are applied.
 */
public final class Account {

    private final String accountId;
    private final long openingBalance;

    private long balance;
    private long feesPaid;

    public Account(String accountId, long openingBalance) {
        this.accountId = accountId;
        this.openingBalance = openingBalance;
        this.balance = openingBalance;
        this.feesPaid = 0L;
    }

    public String accountId() {
        return accountId;
    }

    public long openingBalance() {
        return openingBalance;
    }

    public long balance() {
        return balance;
    }

    public long feesPaid() {
        return feesPaid;
    }

    /** Adds money to the account without any fee (topups and refunds). */
    public void credit(long amount) {
        this.balance += amount;
    }

    /**
     * Deducts the purchase amount and its fee from the balance and books the fee
     * as paid. Callers must check {@code balance() >= amount + fee} beforehand.
     */
    public void debitWithFee(long amount, long fee) {
        this.balance -= amount + fee;
        this.feesPaid += fee;
    }

    /** Difference between the current balance and the opening balance. */
    public long netChange() {
        return this.balance - this.openingBalance;
    }
}
