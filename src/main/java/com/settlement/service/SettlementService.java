package com.settlement.service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.settlement.dto.input.AccountInputDto;
import com.settlement.dto.input.FeedInputDto;
import com.settlement.dto.input.TxInputDto;
import com.settlement.dto.output.AccountOutputDto;
import com.settlement.dto.output.AppliedTxDto;
import com.settlement.dto.output.FeesOutputDto;
import com.settlement.dto.output.RejectedTxDto;
import com.settlement.dto.output.SettlementResultDto;
import com.settlement.dto.output.TotalsOutputDto;
import com.settlement.entity.Account;
import com.settlement.entity.RejectionReason;
import com.settlement.entity.RefundWindow;
import com.settlement.entity.SettlementTransaction;
import com.settlement.entity.TransactionType;
import com.settlement.repository.SettlementLedgerRepository;
import com.settlement.repository.SettlementLedgerRepositoryFactory;

/**
 * Runs one feed through the settlement rules.
 *
 * <p>Processing order comes only from the data: every row is sorted by the instant of
 * its {@code at} field and then by the ordinal order of its {@code txId}, so neither the
 * order of the input rows nor the system time zone can influence the result.</p>
 */
@Service
public class SettlementService {

    private static final Comparator<SettlementTransaction> PROCESSING_ORDER =
            Comparator.comparing(SettlementTransaction::instant)
                    .thenComparing(SettlementTransaction::txId,
                            Comparator.nullsFirst(Comparator.naturalOrder()));

    private final Map<TransactionType, TransactionHandler> handlers;
    private final SettlementLedgerRepositoryFactory repositoryFactory;
    private final FeeCalculator feeCalculator;

    public SettlementService(List<TransactionHandler> handlers,
                             SettlementLedgerRepositoryFactory repositoryFactory,
                             FeeCalculator feeCalculator) {
        this.handlers = indexByType(handlers);
        this.repositoryFactory = repositoryFactory;
        this.feeCalculator = feeCalculator;
    }

    public SettlementResultDto settle(FeedInputDto feed) {
        SettlementLedgerRepository ledger = this.repositoryFactory.create();
        registerAccounts(feed.accounts(), ledger);
        SettlementContext context = new SettlementContext(
                ledger,
                this.feeCalculator,
                feed.feeBps(),
                feed.feeRounding(),
                RefundWindow.ofDays(feed.refundWindowDays()));

        List<SettlementTransaction> transactions = parse(feed.txs());
        transactions.sort(PROCESSING_ORDER);

        List<AppliedTxDto> applied = new ArrayList<>();
        List<RejectedTxDto> rejected = new ArrayList<>();
        for (SettlementTransaction transaction : transactions) {
            process(transaction, context, applied, rejected);
        }

        return new SettlementResultDto(
                toAccountOutputs(ledger.accountsSorted()),
                new FeesOutputDto(context.collectedFees()),
                applied,
                rejected,
                new TotalsOutputDto(context.topupTotal(), context.purchaseTotal(), context.refundTotal()));
    }

    private void process(SettlementTransaction transaction, SettlementContext context,
                         List<AppliedTxDto> applied, List<RejectedTxDto> rejected) {
        SettlementLedgerRepository ledger = context.ledger();

        if (ledger.hasCanonicalTransaction(transaction.txId())) {
            SettlementTransaction canonical = ledger.findCanonicalTransaction(transaction.txId()).orElseThrow();
            RejectionReason reason = canonical.matchesCanonicalFields(transaction)
                    ? RejectionReason.DUPLICATE
                    : RejectionReason.CONFLICT;
            rejected.add(reject(transaction, reason));
            return;
        }
        ledger.registerCanonicalTransaction(transaction);

        Account account = transaction.accountId() == null ? null : ledger.findAccount(transaction.accountId());
        if (account == null) {
            rejected.add(reject(transaction, RejectionReason.UNKNOWN_ACCOUNT));
            return;
        }
        if (transaction.amount() <= 0L) {
            rejected.add(reject(transaction, RejectionReason.INVALID_AMOUNT));
            return;
        }

        TransactionHandler handler = this.handlers.get(transaction.type());
        if (handler == null) {
            throw new IllegalStateException("No handler for transaction type " + transaction.type());
        }
        TransactionOutcome outcome = handler.handle(transaction, account, context);
        if (outcome.applied()) {
            applied.add(new AppliedTxDto(
                    transaction.txId(), transaction.type().code(), transaction.amount(), outcome.fee()));
        } else {
            rejected.add(reject(transaction, outcome.reason()));
        }
    }

    private static RejectedTxDto reject(SettlementTransaction transaction, RejectionReason reason) {
        return new RejectedTxDto(transaction.txId(), reason.code());
    }

    private static void registerAccounts(List<AccountInputDto> accounts, SettlementLedgerRepository ledger) {
        for (AccountInputDto account : accounts) {
            if (account == null) {
                continue;
            }
            ledger.registerAccount(new Account(account.accountId(), account.openingBalance()));
        }
    }

    private static List<AccountOutputDto> toAccountOutputs(List<Account> accounts) {
        List<AccountOutputDto> outputs = new ArrayList<>(accounts.size());
        for (Account account : accounts) {
            outputs.add(new AccountOutputDto(
                    account.accountId(),
                    account.openingBalance(),
                    account.balance(),
                    account.feesPaid()));
        }
        return outputs;
    }

    private static List<SettlementTransaction> parse(List<TxInputDto> rows) {
        List<SettlementTransaction> parsed = new ArrayList<>(rows.size());
        for (TxInputDto row : rows) {
            parsed.add(parse(row));
        }
        return parsed;
    }

    private static SettlementTransaction parse(TxInputDto row) {
        if (row == null) {
            throw new IllegalArgumentException("The feed contains an empty transaction row");
        }
        TransactionType type = TransactionType.fromCode(row.type())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown transaction type '" + row.type() + "' in transaction '" + row.txId() + "'"));
        return new SettlementTransaction(
                row.txId(),
                type,
                row.accountId(),
                row.amount(),
                parseInstant(row),
                row.originalTxId());
    }

    private static Instant parseInstant(TxInputDto row) {
        if (row.at() == null) {
            throw new IllegalArgumentException("Transaction '" + row.txId() + "' has no 'at' timestamp");
        }
        try {
            return OffsetDateTime.parse(row.at()).toInstant();
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    "Transaction '" + row.txId() + "' has an invalid 'at' timestamp: " + row.at(), exception);
        }
    }

    private static Map<TransactionType, TransactionHandler> indexByType(List<TransactionHandler> handlers) {
        Map<TransactionType, TransactionHandler> indexed = new EnumMap<>(TransactionType.class);
        for (TransactionHandler handler : handlers) {
            TransactionHandler previous = indexed.put(handler.supportedType(), handler);
            if (previous != null) {
                throw new IllegalStateException(
                        "Two handlers registered for type " + handler.supportedType());
            }
        }
        return indexed;
    }
}
