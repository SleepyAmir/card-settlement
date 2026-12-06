package com.settlement.service;

import com.settlement.entity.RefundWindow;
import com.settlement.repository.SettlementLedgerRepository;

/**
 * Everything the handlers need while processing one run: the ledger, the fee settings,
 * the optional refund window and the running totals. One instance per run, never shared.
 */
public final class SettlementContext {

    private final SettlementLedgerRepository ledger;
    private final FeeCalculator feeCalculator;
    private final int feeBps;
    private final int feeRounding;
    private final RefundWindow refundWindow;

    private long collectedFees;
    private long topupTotal;
    private long purchaseTotal;
    private long refundTotal;

    public SettlementContext(SettlementLedgerRepository ledger, FeeCalculator feeCalculator,
                             int feeBps, int feeRounding, RefundWindow refundWindow) {
        this.ledger = ledger;
        this.feeCalculator = feeCalculator;
        this.feeBps = feeBps;
        this.feeRounding = feeRounding;
        this.refundWindow = refundWindow == null ? RefundWindow.unlimited() : refundWindow;
    }

    public SettlementLedgerRepository ledger() {
        return this.ledger;
    }

    /** The refund window of this run, never {@code null}. */
    public RefundWindow refundWindow() {
        return this.refundWindow;
    }

    public long calculateFee(long amount) {
        return this.feeCalculator.calculate(amount, this.feeBps, this.feeRounding);
    }

    public void addCollectedFee(long fee) {
        this.collectedFees += fee;
    }

    public void addTopup(long amount) {
        this.topupTotal += amount;
    }

    public void addPurchase(long amount) {
        this.purchaseTotal += amount;
    }

    public void addRefund(long amount) {
        this.refundTotal += amount;
    }

    public long collectedFees() {
        return this.collectedFees;
    }

    public long topupTotal() {
        return this.topupTotal;
    }

    public long purchaseTotal() {
        return this.purchaseTotal;
    }

    public long refundTotal() {
        return this.refundTotal;
    }
}
