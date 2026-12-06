package com.settlement.dto.output;

/** Sum of the applied amounts per transaction type. */
public record TotalsOutputDto(long topup, long purchase, long refund) {
}
