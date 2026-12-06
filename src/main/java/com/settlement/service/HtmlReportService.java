package com.settlement.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import com.settlement.dto.output.AccountOutputDto;
import com.settlement.dto.output.AppliedTxDto;
import com.settlement.dto.output.RejectedTxDto;
import com.settlement.dto.output.SettlementResultDto;
import com.settlement.entity.RejectionReason;
import com.settlement.entity.TransactionType;

/**
 * Renders the offline Persian dashboard {@code index.html} from {@code templates/report.html}.
 *
 * <p>The template only prints values; every number is prepared here, once in Latin
 * digits for the {@code data-v} attributes and once in Persian digits with thousand
 * separators for the visible text.</p>
 */
@Service
public class HtmlReportService {

    private static final String TEMPLATE = "report";
    private static final char[] PERSIAN_DIGITS = {'۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'};
    private static final char THOUSANDS_SEPARATOR = '\u066C';

    private final TemplateEngine templateEngine;

    public HtmlReportService(TemplateEngine templateEngine) {
        this.templateEngine = templateEngine;
    }

    public void writeReport(Path indexPath, SettlementResultDto result) {
        if (indexPath == null) {
            throw new IllegalArgumentException("The report path is missing");
        }
        String html = this.templateEngine.process(TEMPLATE, buildContext(result));
        try {
            Path parent = indexPath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(indexPath, html, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot write the report file: " + indexPath, exception);
        }
    }

    private Context buildContext(SettlementResultDto result) {
        Context context = new Context();
        long topup = result.totals().topup();
        long purchase = result.totals().purchase();
        long refund = result.totals().refund();
        long feesCollected = result.fees().collected();
        int rejectedCount = result.rejected().size();
        int appliedCount = result.applied().size();

        context.setVariable("txsEmpty", appliedCount == 0 && rejectedCount == 0);
        context.setVariable("txCountText", persianNumber(appliedCount + rejectedCount));
        context.setVariable("appliedCountText", persianNumber(appliedCount));
        context.setVariable("rejectedCountText", persianNumber(rejectedCount));
        context.setVariable("rejectedCount", rejectedCount);

        context.setVariable("feesCollected", feesCollected);
        context.setVariable("feesCollectedText", persianNumber(feesCollected));
        context.setVariable("topupTotal", topup);
        context.setVariable("topupTotalText", persianNumber(topup));
        context.setVariable("purchaseTotal", purchase);
        context.setVariable("purchaseTotalText", persianNumber(purchase));
        context.setVariable("refundTotal", refund);
        context.setVariable("refundTotalText", persianNumber(refund));

        context.setVariable("accounts", accountRows(result.accounts()));
        context.setVariable("applied", appliedRows(result.applied()));
        context.setVariable("rejected", rejectedRows(result.rejected()));
        context.setVariable("reasonBadges", reasonBadges(result.rejected()));
        return context;
    }

    private static List<AccountRow> accountRows(List<AccountOutputDto> accounts) {
        List<AccountRow> rows = new ArrayList<>(accounts.size());
        for (AccountOutputDto account : accounts) {
            long netChange = account.balance() - account.openingBalance();
            rows.add(new AccountRow(
                    account.accountId(),
                    persianNumber(account.openingBalance()),
                    persianNumber(netChange),
                    persianNumber(account.balance()),
                    persianNumber(account.feesPaid()),
                    netChange >= 0));
        }
        return rows;
    }

    private static List<AppliedRow> appliedRows(List<AppliedTxDto> applied) {
        List<AppliedRow> rows = new ArrayList<>(applied.size());
        for (AppliedTxDto tx : applied) {
            rows.add(new AppliedRow(
                    tx.txId(),
                    typeLabel(tx.type()),
                    persianNumber(tx.amount()),
                    persianNumber(tx.fee())));
        }
        return rows;
    }

    private static List<RejectedRow> rejectedRows(List<RejectedTxDto> rejected) {
        List<RejectedRow> rows = new ArrayList<>(rejected.size());
        for (RejectedTxDto tx : rejected) {
            rows.add(new RejectedRow(tx.txId(), reasonLabel(tx.reason())));
        }
        return rows;
    }

    private static List<ReasonBadge> reasonBadges(List<RejectedTxDto> rejected) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (RejectedTxDto tx : rejected) {
            counts.merge(tx.reason(), 1L, Long::sum);
        }
        List<ReasonBadge> badges = new ArrayList<>(counts.size());
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            badges.add(new ReasonBadge(
                    entry.getKey(),
                    reasonLabel(entry.getKey()),
                    entry.getValue(),
                    persianNumber(entry.getValue())));
        }
        return badges;
    }

    private static String typeLabel(String typeCode) {
        return TransactionType.fromCode(typeCode)
                .map(HtmlReportService::typeLabel)
                .orElse(typeCode);
    }

    private static String typeLabel(TransactionType type) {
        return switch (type) {
            case TOPUP -> "شارژ حساب";
            case PURCHASE -> "خرید";
            case REFUND -> "بازپرداخت";
        };
    }

    private static String reasonLabel(String reasonCode) {
        return RejectionReason.fromCode(reasonCode)
                .map(RejectionReason::persianLabel)
                .orElse(reasonCode);
    }

    /**
     * Formats a number with Persian digits and thousands separators, e.g. {@code 1545300}
     * becomes {@code ۱٬۵۴۵٬۳۰۰}. Only the visible text uses this; machine readable
     * attributes keep Latin digits.
     */
    static String persianNumber(long value) {
        boolean negative = value < 0;
        String digits = Long.toString(Math.abs(value));
        StringBuilder grouped = new StringBuilder(digits.length() + digits.length() / 3);
        int positionFromEnd = 0;
        for (int i = digits.length() - 1; i >= 0; i--) {
            grouped.append(digits.charAt(i));
            positionFromEnd++;
            if (positionFromEnd % 3 == 0 && i > 0) {
                grouped.append(THOUSANDS_SEPARATOR);
            }
        }
        String ascii = grouped.reverse().toString();
        StringBuilder output = new StringBuilder(ascii.length() + 1);
        if (negative) {
            output.append('-');
        }
        for (int i = 0; i < ascii.length(); i++) {
            char character = ascii.charAt(i);
            if (character >= '0' && character <= '9') {
                output.append(PERSIAN_DIGITS[character - '0']);
            } else {
                output.append(character);
            }
        }
        return output.toString();
    }

    /** One row of the accounts table. */
    public record AccountRow(
            String accountId,
            String openingBalanceText,
            String netChangeText,
            String balanceText,
            String feesPaidText,
            boolean positiveChange) {
    }

    /** One row of the applied transactions table. */
    public record AppliedRow(String txId, String typeLabel, String amountText, String feeText) {
    }

    /** One row of the rejected transactions table. */
    public record RejectedRow(String txId, String reasonLabel) {
    }

    /** A count badge for one rejection reason. */
    public record ReasonBadge(String code, String label, long count, String countText) {
    }
}
