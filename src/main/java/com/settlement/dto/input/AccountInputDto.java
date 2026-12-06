package com.settlement.dto.input;

/**
 * One account row of the input feed.
 */
public record AccountInputDto(String accountId, long openingBalance) {
}
