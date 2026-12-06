package com.settlement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class IntegerHalfUpFeeCalculatorTest {

    private final FeeCalculator calculator = new IntegerHalfUpFeeCalculator();

    @Test
    @DisplayName("a fee exactly on the midpoint rounds up, not to even")
    void roundsMidpointHalfUp() {
        // 150000 * 150 / 10000 = 2250, which is 22.5 steps of 100 -> 2300
        assertEquals(2300L, calculator.calculate(150_000L, 150, 100));
    }

    @Test
    @DisplayName("the fee is not truncated to whole percents")
    void doesNotTruncateSmallFees() {
        // 10051 * 99 / 10000 = 99.5049 -> one step of 1 -> 100
        assertEquals(100L, calculator.calculate(10_051L, 99, 1));
    }

    @Test
    @DisplayName("18540 rounds down to 18500")
    void roundsDownBelowMidpoint() {
        assertEquals(18_500L, calculator.calculate(1_236_000L, 150, 100));
    }

    @Test
    @DisplayName("5775 rounds up to 5800")
    void roundsUpAboveMidpoint() {
        assertEquals(5_800L, calculator.calculate(385_000L, 150, 100));
    }

    @Test
    @DisplayName("no basis points means no fee at all")
    void zeroBasisPointsMeansZeroFee() {
        assertEquals(0L, calculator.calculate(123_456_789L, 0, 100));
    }

    @Test
    @DisplayName("large amounts stay exact in 64 bit arithmetic")
    void handlesLargeAmounts() {
        // 100000000 * 1000 / 10000 = 10000000 exactly
        assertEquals(10_000_000L, calculator.calculate(100_000_000L, 1000, 1));
        assertEquals(10_000_000L, calculator.calculate(100_000_000L, 1000, 100));
    }

    @Test
    @DisplayName("a fee below half a rounding step rounds to zero")
    void roundsTinyFeeToZero() {
        // 1000 * 150 / 10000 = 15 -> 0.15 steps of 100 -> 0
        assertEquals(0L, calculator.calculate(1_000L, 150, 100));
    }
}
