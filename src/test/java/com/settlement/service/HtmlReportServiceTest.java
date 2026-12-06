package com.settlement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import com.settlement.dto.output.AccountOutputDto;
import com.settlement.dto.output.AppliedTxDto;
import com.settlement.dto.output.FeesOutputDto;
import com.settlement.dto.output.RejectedTxDto;
import com.settlement.dto.output.SettlementResultDto;
import com.settlement.dto.output.TotalsOutputDto;

class HtmlReportServiceTest {

    @TempDir
    Path temporaryDirectory;

    private HtmlReportService reportService;

    @BeforeEach
    void setUp() {
        this.reportService = new HtmlReportService(templateEngine());
    }

    @Test
    @DisplayName("the five summary cards carry the exact machine readable values")
    void rendersSummaryValues() throws IOException {
        String html = render(sampleResult());

        assertExactlyOnce(html, "data-k=\"fees.collected\"");
        assertExactlyOnce(html, "data-k=\"totals.topup\"");
        assertExactlyOnce(html, "data-k=\"totals.purchase\"");
        assertExactlyOnce(html, "data-k=\"totals.refund\"");
        assertExactlyOnce(html, "data-k=\"rejected.count\"");

        assertHasValue(html, "fees.collected", "23200");
        assertHasValue(html, "totals.topup", "1500000");
        assertHasValue(html, "totals.purchase", "1545000");
        assertHasValue(html, "totals.refund", "500000");
        assertHasValue(html, "rejected.count", "4");
    }

    @Test
    @DisplayName("every account row is marked with data-account and shows the net change")
    void rendersAccounts() throws IOException {
        String html = render(sampleResult());

        for (String accountId : List.of("C-1", "C-2", "C-3")) {
            assertExactlyOnce(html, "data-account=\"" + accountId + "\"");
        }
        assertTrue(html.contains(HtmlReportService.persianNumber(-454_700L)), "net change is visible");
        assertTrue(html.contains("۱٬۵۴۵٬۳۰۰"), "final balance is visible");
    }

    @Test
    @DisplayName("each rejected row shows the isolated txId next to its Persian reason")
    void rendersRejectedRows() throws IOException {
        String html = render(sampleResult());

        assertTrue(html.matches("(?s).*<td class=\"mono\">T-2</td>\\s*<td class=\"reason\">تکراری</td>.*"));
        assertTrue(html.matches("(?s).*<td class=\"mono\">T-3</td>\\s*<td class=\"reason\">موجودی ناکافی</td>.*"));
        assertTrue(html.matches("(?s).*<td class=\"mono\">T-4</td>\\s*<td class=\"reason\">تعارض شناسه</td>.*"));
        assertTrue(html.matches("(?s).*<td class=\"mono\">T-6</td>\\s*<td class=\"reason\">حساب ناشناس</td>.*"));

        assertExactlyOnce(html, "data-k=\"reason.duplicate\"");
        assertHasValue(html, "reason.duplicate", "1");
        assertHasValue(html, "reason.insufficient_funds", "1");
        assertHasValue(html, "reason.conflict", "1");
        assertHasValue(html, "reason.unknown_account", "1");
    }

    @Test
    @DisplayName("the empty state appears only for a feed without transactions")
    void rendersEmptyStateOnlyWhenEmpty() throws IOException {
        String emptyHtml = render(emptyResult());

        assertExactlyOnce(emptyHtml, "data-k=\"empty\"");
        assertTrue(emptyHtml.contains("داده‌ای نیست"));
        assertHasValue(emptyHtml, "fees.collected", "0");
        assertHasValue(emptyHtml, "rejected.count", "0");

        String filledHtml = render(sampleResult());
        assertFalse(filledHtml.contains("data-k=\"empty\""));
    }

    @Test
    @DisplayName("the page is right to left and loads nothing from the network")
    void rendersFullyOfflinePage() throws IOException {
        String html = render(sampleResult());

        assertTrue(html.contains("dir=\"rtl\""));
        assertTrue(html.contains("lang=\"fa\""));
        assertTrue(html.contains("Tahoma, system-ui, sans-serif"));
        assertFalse(html.contains("http://"));
        assertFalse(html.contains("https://"));
        assertFalse(html.contains("<script"));
        assertFalse(html.contains("fetch("));
        assertFalse(html.contains("XMLHttpRequest"));
        assertFalse(html.contains("@import"));
        assertFalse(html.contains("url("));
        assertFalse(html.contains("<link"));
        assertFalse(html.contains("<img"));
    }

    @Test
    @DisplayName("an out_of_window row shows the exact Persian label next to its id")
    void rendersOutOfWindowRejection() throws IOException {
        SettlementResultDto result = new SettlementResultDto(
                List.of(new AccountOutputDto("C-1", 1_000L, 1_000L, 0L)),
                new FeesOutputDto(0L),
                List.of(new AppliedTxDto("P-1", "purchase", 500L, 0L)),
                List.of(new RejectedTxDto("R-1", "out_of_window")),
                new TotalsOutputDto(0L, 500L, 0L));

        String html = render(result);

        assertTrue(html.matches("(?s).*<td class=\"mono\">R-1</td>\\s*<td class=\"reason\">خارج از مهلت</td>.*"));
        assertHasValue(html, "reason.out_of_window", "1");
        assertHasValue(html, "rejected.count", "1");
    }

    @Test
    @DisplayName("Latin digits stay inside data-v while the text uses Persian digits")
    void keepsDataAttributesAscii() {
        assertEquals("۱٬۵۴۵٬۳۰۰", HtmlReportService.persianNumber(1_545_300L));
        assertEquals("۰", HtmlReportService.persianNumber(0L));
        assertEquals("-۱٬۲۳۴", HtmlReportService.persianNumber(-1_234L));
    }

    // --- helpers -----------------------------------------------------------

    private String render(SettlementResultDto result) throws IOException {
        Path indexPath = this.temporaryDirectory.resolve("index.html");
        this.reportService.writeReport(indexPath, result);
        return Files.readString(indexPath, StandardCharsets.UTF_8);
    }

    /** Asserts that the element carrying {@code data-k="<key>"} also carries the value. */
    private static void assertHasValue(String html, String dataKey, String expectedValue) {
        int index = html.indexOf("data-k=\"" + dataKey + "\"");
        assertTrue(index >= 0, "missing data-k=" + dataKey);
        int start = html.lastIndexOf('<', index);
        int end = html.indexOf('>', index);
        String element = html.substring(start, end + 1);
        assertTrue(element.contains("data-v=\"" + expectedValue + "\""),
                dataKey + " should have data-v=" + expectedValue + " but was: " + element);
    }

    private static void assertExactlyOnce(String html, String needle) {
        int count = html.split(java.util.regex.Pattern.quote(needle), -1).length - 1;
        assertEquals(1, count, needle + " should appear exactly once");
    }

    private static TemplateEngine templateEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(false);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    private static SettlementResultDto sampleResult() {
        return new SettlementResultDto(
                List.of(
                        new AccountOutputDto("C-1", 2_000_000L, 1_545_300L, 9_700L),
                        new AccountOutputDto("C-2", 0L, 886_500L, 13_500L),
                        new AccountOutputDto("C-3", 500_000L, 500_000L, 0L)),
                new FeesOutputDto(23_200L),
                List.of(
                        new AppliedTxDto("T-1", "topup", 1_500_000L, 0L),
                        new AppliedTxDto("T-2", "purchase", 645_000L, 9_700L)),
                List.of(
                        new RejectedTxDto("T-2", "duplicate"),
                        new RejectedTxDto("T-3", "insufficient_funds"),
                        new RejectedTxDto("T-4", "conflict"),
                        new RejectedTxDto("T-6", "unknown_account")),
                new TotalsOutputDto(1_500_000L, 1_545_000L, 500_000L));
    }

    private static SettlementResultDto emptyResult() {
        return new SettlementResultDto(
                List.of(new AccountOutputDto("C-1", 2_000_000L, 2_000_000L, 0L)),
                new FeesOutputDto(0L),
                List.of(),
                List.of(),
                new TotalsOutputDto(0L, 0L, 0L));
    }
}
