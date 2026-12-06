package com.settlement.dto.output;

/** One rejected transaction row with its machine readable reason code. */
public record RejectedTxDto(String txId, String reason) {
}
