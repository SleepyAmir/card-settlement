package com.settlement.service;

import org.springframework.stereotype.Component;

/**
 * Fee calculation in pure {@code long} arithmetic.
 *
 * <p>{@code amount * feeBps / 10_000} is rounded half-up to the nearest multiple of
 * {@code feeRounding}. The half-up step is folded into the integer division by adding
 * half of the denominator before dividing, so no {@code float}, {@code double} or
 * {@link Math#round(double)} ever touches the value and large amounts stay exact.</p>
 */
@Component
public class IntegerHalfUpFeeCalculator implements FeeCalculator {

    private static final long BPS_SCALE = 10_000L;

    @Override
    public long calculate(long amount, int feeBps, int feeRounding) {
        if (feeBps == 0) {
            return 0L;
        }
        if (feeRounding <= 0) {
            throw new IllegalArgumentException("feeRounding must be positive but was " + feeRounding);
        }
        long halfOfDenominator = BPS_SCALE * feeRounding;
        long denominator = 2L * BPS_SCALE * feeRounding;
        long numerator = 2L * amount * feeBps + halfOfDenominator;
        return (numerator / denominator) * feeRounding;
    }
}
