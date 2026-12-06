package com.settlement.dto.output;

import java.util.List;

/**
 * The complete result of one settlement run, serialized as {@code result.json}.
 * Field order is the output key order.
 */
public record SettlementResultDto(
        List<AccountOutputDto> accounts,
        FeesOutputDto fees,
        List<AppliedTxDto> applied,
        List<RejectedTxDto> rejected,
        TotalsOutputDto totals) {
}
