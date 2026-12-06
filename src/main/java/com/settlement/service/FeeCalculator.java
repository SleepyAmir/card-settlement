package com.settlement.service;

/** Computes the fee of a purchase amount. */
public interface FeeCalculator {

    /**
     * @param amount      the purchase amount, positive
     * @param feeBps      the fee in basis points (1/100 of a percent)
     * @param feeRounding the step the fee is rounded to
     * @return the fee, always a whole number of currency units
     */
    long calculate(long amount, int feeBps, int feeRounding);
}
