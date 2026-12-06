package com.settlement.dto.input;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The whole input feed.
 *
 * <p>{@code refundWindowDays} is optional: when present it is enforced as the refund window,
 * and when {@code null} refunds are not limited by age. Unknown fields are ignored so a feed
 * with extra keys still loads.</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FeedInputDto(
        int feeBps,
        int feeRounding,
        Integer refundWindowDays,
        List<AccountInputDto> accounts,
        List<TxInputDto> txs) {

    public FeedInputDto {
        accounts = accounts == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(accounts));
        txs = txs == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(txs));
    }
}
