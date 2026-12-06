package com.settlement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.settlement.dto.input.AccountInputDto;
import com.settlement.dto.input.FeedInputDto;
import com.settlement.dto.input.TxInputDto;
import com.settlement.dto.output.AccountOutputDto;
import com.settlement.dto.output.AppliedTxDto;
import com.settlement.dto.output.RejectedTxDto;
import com.settlement.dto.output.SettlementResultDto;
import com.settlement.repository.SettlementLedgerRepositoryFactory;

class SettlementServiceTest {

    private final SettlementService service = new SettlementService(
            List.of(new TopupTransactionHandler(),
                    new PurchaseTransactionHandler(),
                    new RefundTransactionHandler()),
            new SettlementLedgerRepositoryFactory(),
            new IntegerHalfUpFeeCalculator());

    @Test
    @DisplayName("txId ties are broken by ordinal order: E-10 before E-9 and B-1 before a-1")
    void breaksTiesByOrdinalTxId() {
        SettlementResultDto result = settle(feed(0, 100,
                accounts(account("ACC-1", 1000L)),
                tx("E-9", "purchase", "ACC-1", 600L, at("2026-02-01T12:00:00Z"), null),
                tx("E-10", "purchase", "ACC-1", 600L, at("2026-02-01T15:30:00+03:30"), null),
                tx("B-1", "purchase", "ACC-1", 700L, at("2026-02-01T07:30:00-04:30"), null),
                tx("a-1", "purchase", "ACC-1", 1000L, at("2026-02-01T12:00:00Z"), null)));

        assertEquals(List.of("B-1"), appliedIds(result));
        assertEquals(List.of("E-10", "E-9", "a-1"), rejectedIds(result));
        assertEquals(300L, balanceOf(result, "ACC-1"));
    }

    @Test
    @DisplayName("the instant, not the offset text, orders the rows")
    void ordersByInstantAcrossOffsets() {
        SettlementResultDto result = settle(feed(0, 100,
                accounts(account("ACC-1", 1000L)),
                tx("O-1", "purchase", "ACC-1", 900L, at("2026-02-01T12:00:00Z"), null),
                tx("O-2", "purchase", "ACC-1", 900L, at("2026-02-01T15:29:00+03:30"), null)));

        assertEquals(List.of("O-2"), appliedIds(result));
        assertEquals(List.of("O-1"), rejectedIds(result));
        assertEquals(100L, balanceOf(result, "ACC-1"));
    }

    @Test
    @DisplayName("a repeat of a rejected first version is still a duplicate")
    void repeatsOfRejectedCanonicalAreDuplicates() {
        SettlementResultDto result = settle(feed(0, 100,
                accounts(account("ACC-1", 1000L)),
                tx("U-1", "purchase", "NOPE", 500L, at("2026-02-01T10:00:00Z"), null),
                tx("U-1", "purchase", "NOPE", 500L, at("2026-02-01T11:00:00Z"), null)));

        assertEquals(List.of(), appliedIds(result));
        assertEquals(List.of("U-1", "U-1"), rejectedIds(result));
        assertEquals(List.of("unknown_account", "duplicate"), rejectedReasons(result));
    }

    @Test
    @DisplayName("three versions of one txId: applied, duplicate, conflict")
    void detectsTripleConflict() {
        SettlementResultDto result = settle(feed(0, 100,
                accounts(account("ACC-1", 1000L)),
                tx("C-1", "topup", "ACC-1", 100L, at("2026-02-01T10:00:00Z"), null),
                tx("C-1", "topup", "ACC-1", 100L, at("2026-02-01T10:01:00Z"), null),
                tx("C-1", "topup", "ACC-1", 200L, at("2026-02-01T10:02:00Z"), null)));

        assertEquals(List.of("C-1"), appliedIds(result));
        assertEquals(List.of("duplicate", "conflict"), rejectedReasons(result));
        assertEquals(1100L, balanceOf(result, "ACC-1"));
    }

    @Test
    @DisplayName("a balance of exactly amount + fee is enough, one unit less is not")
    void allowsExactBalanceBoundary() {
        SettlementResultDto result = settle(feed(150, 100,
                accounts(account("X-1", 152_300L)),
                tx("B-1", "purchase", "X-1", 150_000L, at("2026-04-01T10:00:00Z"), null)));

        assertEquals(List.of("B-1"), appliedIds(result));
        assertEquals(0L, balanceOf(result, "X-1"));
        assertEquals(2300L, result.accounts().get(0).feesPaid());

        SettlementResultDto tooPoor = settle(feed(150, 100,
                accounts(account("X-2", 152_299L)),
                tx("B-2", "purchase", "X-2", 150_000L, at("2026-04-01T10:00:00Z"), null)));

        assertEquals(List.of(), appliedIds(tooPoor));
        assertEquals(List.of("insufficient_funds"), rejectedReasons(tooPoor));
        assertEquals(152_299L, balanceOf(tooPoor, "X-2"));
        assertEquals(0L, tooPoor.fees().collected());
    }

    @Test
    @DisplayName("partial refunds may add up to exactly the purchase amount, one more is too much")
    void checksRefundableRemainder() {
        SettlementResultDto result = settle(feed(0, 100,
                accounts(account("RF-1", 1000L)),
                tx("P-1", "purchase", "RF-1", 500L, at("2026-05-01T09:00:00Z"), null),
                tx("R-1", "refund", "RF-1", 200L, at("2026-05-01T10:00:00Z"), "P-1"),
                tx("R-2", "refund", "RF-1", 301L, at("2026-05-01T11:00:00Z"), "P-1"),
                tx("R-3", "refund", "RF-1", 300L, at("2026-05-01T12:00:00Z"), "P-1"),
                tx("R-4", "refund", "RF-1", 1L, at("2026-05-01T13:00:00Z"), "P-1")));

        assertEquals(List.of("P-1", "R-1", "R-3"), appliedIds(result));
        assertEquals(List.of("R-2", "R-4"), rejectedIds(result));
        assertEquals(List.of("refund_exceeds", "refund_exceeds"), rejectedReasons(result));
        assertEquals(1000L, balanceOf(result, "RF-1"));
        assertEquals(500L, result.totals().refund());
    }

    @Test
    @DisplayName("a rejected refund leaves the refundable remainder untouched")
    void rejectedRefundDoesNotConsumeTheRemainder() {
        SettlementResultDto result = settle(feed(0, 100,
                accounts(account("RF-1", 1000L)),
                tx("P-1", "purchase", "RF-1", 500L, at("2026-05-01T09:00:00Z"), null),
                tx("R-1", "refund", "RF-1", 900L, at("2026-05-01T10:00:00Z"), "P-1"),
                tx("R-2", "refund", "RF-1", 500L, at("2026-05-01T11:00:00Z"), "P-1")));

        assertEquals(List.of("P-1", "R-2"), appliedIds(result));
        assertEquals(List.of("R-1"), rejectedIds(result));
        assertEquals(1000L, balanceOf(result, "RF-1"));
        assertEquals(500L, result.totals().refund());
    }

    @Test
    @DisplayName("a refund before its purchase, or at the same instant, cannot find the original")
    void rejectsRefundsThatComeTooEarly() {
        SettlementResultDto beforePurchase = settle(feed(0, 100,
                accounts(account("RO-1", 1000L)),
                tx("R-1", "refund", "RO-1", 100L, at("2026-06-01T09:00:00Z"), "P-1"),
                tx("P-1", "purchase", "RO-1", 500L, at("2026-06-01T10:00:00Z"), null)));

        assertEquals(List.of("P-1"), appliedIds(beforePurchase));
        assertEquals(List.of("R-1"), rejectedIds(beforePurchase));
        assertEquals(List.of("unknown_original"), rejectedReasons(beforePurchase));

        // same instant: the refund id sorts before the purchase id, so it runs first
        SettlementResultDto sameInstant = settle(feed(0, 100,
                accounts(account("RO-1", 1000L)),
                tx("P-1", "purchase", "RO-1", 500L, at("2026-06-01T10:00:00Z"), null),
                tx("A-1", "refund", "RO-1", 100L, at("2026-06-01T10:00:00Z"), "P-1")));

        assertEquals(List.of("P-1"), appliedIds(sameInstant));
        assertEquals(List.of("A-1"), rejectedIds(sameInstant));
        assertEquals(List.of("unknown_original"), rejectedReasons(sameInstant));
    }

    @Test
    @DisplayName("refunds reject unknown ids, topups, refunds and purchases of another account")
    void rejectsInvalidOriginals() {
        SettlementResultDto result = settle(feed(0, 100,
                accounts(account("RO-1", 10_000L), account("RO-2", 10_000L)),
                tx("T-1", "topup", "RO-1", 100L, at("2026-06-01T08:00:00Z"), null),
                tx("P-1", "purchase", "RO-2", 500L, at("2026-06-01T09:00:00Z"), null),
                tx("P-2", "purchase", "RO-2", 100_000L, at("2026-06-01T09:30:00Z"), null),
                tx("R-1", "refund", "RO-1", 10L, at("2026-06-01T10:00:00Z"), null),
                tx("R-2", "refund", "RO-1", 10L, at("2026-06-01T10:10:00Z"), "T-1"),
                tx("R-3", "refund", "RO-1", 10L, at("2026-06-01T10:20:00Z"), "MISSING"),
                tx("R-4", "refund", "RO-1", 10L, at("2026-06-01T10:30:00Z"), "P-2"),
                tx("R-5", "refund", "RO-1", 10L, at("2026-06-01T10:40:00Z"), "P-1")));

        assertEquals(List.of("T-1", "P-1"), appliedIds(result));
        assertEquals(6, result.rejected().size());
        assertEquals(List.of("insufficient_funds", "unknown_original", "unknown_original",
                "unknown_original", "unknown_original", "unknown_original"), rejectedReasons(result));
        assertEquals(10_100L, balanceOf(result, "RO-1"));
    }

    @Test
    @DisplayName("a full refund restores the balance but never the fee")
    void keepsFeesPaidAfterFullRefund() {
        SettlementResultDto result = settle(feed(100, 100,
                accounts(account("FR-1", 20_000L)),
                tx("P-1", "purchase", "FR-1", 10_000L, at("2026-05-01T09:00:00Z"), null),
                tx("R-1", "refund", "FR-1", 10_000L, at("2026-05-02T09:00:00Z"), "P-1")));

        AccountOutputDto account = result.accounts().get(0);
        assertEquals(100L, result.applied().get(0).fee());
        assertEquals(19_900L, account.balance());
        assertEquals(100L, account.feesPaid());
        assertEquals(100L, result.fees().collected());
        assertEquals(10_000L, result.totals().refund());
        assertEquals(10_000L, result.totals().purchase());
    }

    @Test
    @DisplayName("the result does not depend on the order of the input rows")
    void isDeterministicForReversedInput() {
        List<TxInputDto> rows = new ArrayList<>(List.of(
                tx("T-1", "topup", "ACC-1", 500L, at("2026-01-01T09:00:00Z"), null),
                tx("T-2", "purchase", "ACC-1", 300L, at("2026-01-01T10:00:00Z"), null),
                tx("T-2", "purchase", "ACC-1", 300L, at("2026-01-01T10:05:00Z"), null),
                tx("T-3", "refund", "ACC-1", 100L, at("2026-01-01T11:00:00Z"), "T-2"),
                tx("T-4", "purchase", "ACC-1", 100L, at("2026-01-01T12:00:00Z"), null)));

        SettlementResultDto forward = settle(feed(150, 100, accounts(account("ACC-1", 0L)), rows));
        List<TxInputDto> reversed = new ArrayList<>(rows);
        java.util.Collections.reverse(reversed);
        SettlementResultDto backward = settle(feed(150, 100, accounts(account("ACC-1", 0L)), reversed));

        assertEquals(forward, backward);
    }

    @Test
    @DisplayName("an empty feed produces zero totals and keeps every account")
    void handlesEmptyTransactions() {
        SettlementResultDto result = settle(feed(150, 100,
                accounts(account("A-2", 100L), account("A-1", 0L))));

        assertTrue(result.applied().isEmpty());
        assertTrue(result.rejected().isEmpty());
        assertEquals(0L, result.fees().collected());
        assertEquals(0L, result.totals().topup());
        assertEquals(0L, result.totals().purchase());
        assertEquals(0L, result.totals().refund());
        assertEquals(List.of("A-1", "A-2"), result.accounts().stream().map(AccountOutputDto::accountId).toList());
        assertEquals(100L, balanceOf(result, "A-2"));
        assertEquals(0L, balanceOf(result, "A-1"));
    }

    @Test
    @DisplayName("applied rows keep their processing order and only the successful fee is collected")
    void collectsOnlyAppliedFees() {
        SettlementResultDto result = settle(feed(150, 100,
                accounts(account("F-1", 0L)),
                tx("F-1", "topup", "F-1", 152_300L, at("2026-01-01T09:00:00Z"), null),
                tx("F-2", "purchase", "F-1", 150_000L, at("2026-01-01T10:00:00Z"), null),
                tx("F-3", "purchase", "F-1", 150_000L, at("2026-01-01T11:00:00Z"), null)));

        assertEquals(List.of("F-1", "F-2"), appliedIds(result));
        assertEquals(List.of("F-3"), rejectedIds(result));
        assertEquals(2300L, result.fees().collected());
        AppliedTxDto purchase = result.applied().get(1);
        assertEquals(2300L, purchase.fee());
        assertEquals(150_000L, purchase.amount());
        assertEquals("purchase", purchase.type());
        assertEquals(0L, balanceOf(result, "F-1"));
    }

    // --- phase 2: the optional refund window ---------------------------------

    @Test
    @DisplayName("a refund exactly on the window boundary is allowed, even across offsets")
    void allowsRefundExactlyOnWindowBoundary() {
        // purchase at 06:30Z, refund 10 * 86400 seconds later but written with another offset
        SettlementResultDto result = settle(feedWithWindow(10,
                accounts(account("ACC-1", 100_000L)),
                tx("WB-1", "purchase", "ACC-1", 10_000L, at("2026-07-01T10:00:00+03:30"), null),
                tx("WB-2", "refund", "ACC-1", 4_000L, at("2026-07-11T06:30:00Z"), "WB-1")));

        assertEquals(List.of("WB-1", "WB-2"), appliedIds(result));
        assertEquals(List.of(), rejectedIds(result));
        assertEquals(94_000L, balanceOf(result, "ACC-1"));
        assertEquals(4_000L, result.totals().refund());
    }

    @Test
    @DisplayName("one second past the window is rejected as out_of_window")
    void rejectsRefundOneSecondPastWindow() {
        SettlementResultDto result = settle(feedWithWindow(10,
                accounts(account("ACC-1", 100_000L)),
                tx("WB-1", "purchase", "ACC-1", 10_000L, at("2026-07-01T10:00:00+03:30"), null),
                tx("WB-2", "refund", "ACC-1", 4_000L, at("2026-07-11T10:00:01+03:30"), "WB-1")));

        assertEquals(List.of("WB-1"), appliedIds(result));
        assertEquals(List.of("WB-2"), rejectedIds(result));
        assertEquals(List.of("out_of_window"), rejectedReasons(result));
        assertEquals(90_000L, balanceOf(result, "ACC-1"));
        assertEquals(0L, result.totals().refund());
    }

    @Test
    @DisplayName("a refund that is late and too large is reported as out_of_window")
    void prefersOutOfWindowOverRefundExceeds() {
        SettlementResultDto result = settle(feedWithWindow(7,
                accounts(account("ACC-1", 100_000L)),
                tx("PW-1", "purchase", "ACC-1", 50_000L, at("2026-08-01T09:00:00Z"), null),
                tx("PW-2", "refund", "ACC-1", 80_000L, at("2026-08-20T09:00:00Z"), "PW-1")));

        assertEquals(List.of("PW-1"), appliedIds(result));
        assertEquals(List.of("PW-2"), rejectedIds(result));
        assertEquals(List.of("out_of_window"), rejectedReasons(result));
        assertEquals(50_000L, balanceOf(result, "ACC-1"));
        assertEquals(0L, result.totals().refund());
    }

    @Test
    @DisplayName("a late refund leaves balance, totals and the refundable remainder untouched")
    void lateRefundLeavesStateUntouched() {
        SettlementResultDto result = settle(feedWithWindow(7,
                accounts(account("ACC-1", 100_000L)),
                tx("LW-1", "purchase", "ACC-1", 50_000L, at("2026-08-01T09:00:00Z"), null),
                tx("LW-2", "refund", "ACC-1", 20_000L, at("2026-08-08T09:00:01Z"), "LW-1"),
                tx("LW-3", "refund", "ACC-1", 50_000L, at("2026-08-09T09:00:00Z"), "LW-1")));

        assertEquals(List.of("LW-1"), appliedIds(result));
        assertEquals(List.of("out_of_window", "out_of_window"), rejectedReasons(result));
        assertEquals(50_000L, balanceOf(result, "ACC-1"));
        assertEquals(0L, result.totals().refund());
        assertEquals(0L, result.fees().collected());
    }

    @Test
    @DisplayName("without refundWindowDays a refund 200 days later is still applied")
    void appliesOldRefundWhenWindowIsMissing() {
        SettlementResultDto result = settle(feed(0, 100,
                accounts(account("A-1", 20_000L)),
                tx("NW-1", "purchase", "A-1", 10_000L, at("2026-01-01T10:00:00Z"), null),
                tx("NW-2", "refund", "A-1", 10_000L, at("2026-07-20T10:00:00Z"), "NW-1")));

        assertEquals(List.of("NW-1", "NW-2"), appliedIds(result));
        assertEquals(List.of(), rejectedIds(result));
        assertEquals(20_000L, balanceOf(result, "A-1"));
        assertEquals(10_000L, result.totals().refund());
    }

    @Test
    @DisplayName("a window outside 1..365 days makes the feed invalid")
    void rejectsWindowOutsideTheAllowedRange() {
        IllegalArgumentException tooSmall = assertThrows(IllegalArgumentException.class,
                () -> settle(feedWithWindow(0, accounts(account("A-1", 1_000L)))));

        assertTrue(tooSmall.getMessage().contains("refundWindowDays"));
        assertThrows(IllegalArgumentException.class,
                () -> settle(feedWithWindow(366, accounts(account("A-1", 1_000L)))));
    }

    // --- helpers -----------------------------------------------------------

    private SettlementResultDto settle(FeedInputDto feed) {
        return this.service.settle(feed);
    }

    private static java.time.Instant at(String text) {
        return java.time.OffsetDateTime.parse(text).toInstant();
    }

    private static FeedInputDto feed(int feeBps, int feeRounding, List<AccountInputDto> accounts,
                                     TxInputDto... txs) {
        return new FeedInputDto(feeBps, feeRounding, null, accounts, List.of(txs));
    }

    private static FeedInputDto feed(int feeBps, int feeRounding, List<AccountInputDto> accounts,
                                     List<TxInputDto> txs) {
        return new FeedInputDto(feeBps, feeRounding, null, accounts, txs);
    }

    private static FeedInputDto feedWithWindow(Integer refundWindowDays, List<AccountInputDto> accounts,
                                               TxInputDto... txs) {
        return new FeedInputDto(0, 100, refundWindowDays, accounts, List.of(txs));
    }

    private static List<AccountInputDto> accounts(AccountInputDto... accounts) {
        return List.of(accounts);
    }

    private static AccountInputDto account(String accountId, long openingBalance) {
        return new AccountInputDto(accountId, openingBalance);
    }

    private static TxInputDto tx(String txId, String type, String accountId, long amount,
                                 java.time.Instant instant, String originalTxId) {
        return new TxInputDto(txId, type, accountId, amount, instant.toString(), originalTxId);
    }

    private static List<String> appliedIds(SettlementResultDto result) {
        return result.applied().stream().map(AppliedTxDto::txId).toList();
    }

    private static List<String> rejectedIds(SettlementResultDto result) {
        return result.rejected().stream().map(RejectedTxDto::txId).toList();
    }

    private static List<String> rejectedReasons(SettlementResultDto result) {
        return result.rejected().stream().map(RejectedTxDto::reason).toList();
    }

    private static long balanceOf(SettlementResultDto result, String accountId) {
        return result.accounts().stream()
                .filter(account -> account.accountId().equals(accountId))
                .mapToLong(AccountOutputDto::balance)
                .findFirst()
                .orElseThrow();
    }
}
