# AGENTS.md — Card Settlement (Spring Boot 4.2.0 / Java 21)

## Build, Run & Verification Commands
- Build fat JAR & cache dependencies: `bash setup.sh` (`mvn -B package`)
- Execute CLI: `bash run.sh /abs/path/feed.json /abs/path/outdir`
- Offline unit tests: `bash test.sh` (`mvn -B -o test`)
- Challenge self-check: `python3 selfcheck.py`
- Verify after EVERY change: `bash setup.sh && bash test.sh && python3 selfcheck.py`

## Spring Boot 4.2.0 & Architecture Rules
- Strictly CLI mode (`spring.main.web-application-type=none`). NEVER add `spring-boot-starter-web`, Tomcat, JPA, or databases.
- Spring Boot 4.2.0 uses Jackson 3 (`tools.jackson.databind.*`, e.g., `tools.jackson.databind.ObjectMapper` or `tools.jackson.databind.json.JsonMapper`). Do NOT import `com.fasterxml.jackson.*` unless explicitly present on classpath; inject the Spring-managed `ObjectMapper` / `JsonMapper` bean. Exception: Jackson 3 keeps its annotations under `com.fasterxml.jackson.annotation.*` (e.g. `@JsonIgnoreProperties`), so that package is correct and expected.
- Use clean SOLID layered architecture under `com.settlement`:
    - `controller`: CLI entry point (`CommandLineRunner`)
    - `dto.input` & `dto.output`: Java `record`s strictly matching JSON contracts
    - `entity`: domain models (`Account`, `SettlementTransaction`, `AppliedPurchase`, `TransactionType`, `RejectionReason`)
    - `repository`: `SettlementLedgerRepository` interface + per-run `InMemorySettlementLedgerRepository` created via a factory (never share mutable state across runs)
    - `service`: `SettlementService`, `FeeCalculator` (`IntegerHalfUpFeeCalculator`), `TransactionHandler` strategies (`TopupTransactionHandler`, `PurchaseTransactionHandler`, `RefundTransactionHandler`), `FeedIoService`, `HtmlReportService`
- Runtime project directory is READ-ONLY. Write ONLY to `outdir` or `/tmp`. No log files.
- Keep all `.sh` files with LF line endings and no UTF-8 BOM.

## Domain & Output Rules (Non-Negotiable)
1. **64-bit integer money (`long`)**: NEVER use `float`, `double`, or `Math.round` for money/fees.
2. **Exact fee formula**: If `feeBps == 0`, return `0L`. Otherwise:
   `((2L * amount * feeBps + 10_000L * feeRounding) / (20_000L * feeRounding)) * feeRounding`
3. **Deterministic ordering**: Parse `at` with `OffsetDateTime.parse(at).toInstant()`. Sort transactions by `Instant` ascending, tie-break by `txId` using `String::compareTo` (ordinal, case-sensitive: `E-10` < `E-9`, `B-1` < `a-1`). Sort output `accounts` by `accountId` using `String::compareTo`.
4. **Strict rule order (first failure wins)**:
    - Dedupe/Conflict: First row per `txId` in processing order is canonical EVEN IF rejected later. Later rows with the same `txId` compare ONLY `(type, accountId, amount, originalTxId)` with `Objects.equals` (ignore `at`): all equal -> `duplicate`, else -> `conflict`. Stop processing immediately.
    - `unknown_account`: `accountId` not in input `accounts`.
    - `invalid_amount`: `amount <= 0`.
    - `topup`: add `amount` to balance; `fee = 0`.
    - `purchase`: compute `fee`; if `balance < amount + fee` -> `insufficient_funds` (equality is allowed); else deduct `amount + fee` and add `fee` to `feesPaid`.
    - `refund`:
        1) `originalTxId` must refer to an earlier APPLIED purchase on the SAME `accountId`, else `unknown_original`.
        2) (Phase 2 only) If `refundWindowDays != null` and `(txInstant.getEpochSecond() - origInstant.getEpochSecond()) > refundWindowDays * 86400L` -> `out_of_window` (equality allowed).
        3) If `amount > remainingRefundable` -> `refund_exceeds` (rejected refunds do not reduce remaining).
        4) Apply: add `amount` to balance (`fee = 0`; purchase fee is NEVER refunded).
5. **Exact `result.json`**: Only keys `accounts`, `fees`, `applied`, `rejected`, `totals`. No extra keys anywhere. All numbers JSON integers (`long`). UTF-8 without BOM. `applied.size() + rejected.size() == txs.size()`.
6. **Offline SSR `index.html`** (Thymeleaf, zero external URLs/CDNs/fonts/fetch):
    - Single elements with `data-k` and ASCII integer `data-v`: `fees.collected`, `totals.topup`, `totals.purchase`, `totals.refund`, `rejected.count`, and `reason.<code>` (for reasons that occurred, or `0`).
    - Account rows with `data-account="<accountId>"` showing opening balance, net change (`balance - openingBalance`), final balance, `feesPaid`.
    - Rejected rows always visible (no tabs/collapsed `<details>`), `txId` as an isolated token inside its own cell, exact Persian label in the same `<tr>`.
    - Visible `data-k="empty"` element ONLY when `txs` is empty; omit completely when non-empty.