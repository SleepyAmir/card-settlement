package com.settlement.controller;

import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.settlement.dto.input.FeedInputDto;
import com.settlement.dto.output.SettlementResultDto;
import com.settlement.service.FeedIoService;
import com.settlement.service.HtmlReportService;
import com.settlement.service.SettlementService;

/**
 * Command line entry point: {@code feed.json outdir}.
 *
 * <p>Reads the feed, settles it, then writes {@code outdir/result.json} and
 * {@code outdir/index.html}. Anything wrong with the arguments aborts the run so the
 * process exits with a non-zero status.</p>
 */
@Component
public class SettlementCliController implements CommandLineRunner {

    private static final String RESULT_FILE = "result.json";
    private static final String REPORT_FILE = "index.html";

    private final FeedIoService feedIoService;
    private final SettlementService settlementService;
    private final HtmlReportService htmlReportService;

    public SettlementCliController(FeedIoService feedIoService,
                                   SettlementService settlementService,
                                   HtmlReportService htmlReportService) {
        this.feedIoService = feedIoService;
        this.settlementService = settlementService;
        this.htmlReportService = htmlReportService;
    }

    @Override
    public void run(String... args) {
        if (args == null || args.length < 2) {
            throw new IllegalArgumentException(
                    "Usage: card-settlement <feed.json> <output-dir> (both arguments are required)");
        }
        Path feedPath = parsePath(args[0], "input feed");
        Path outputDirectory = parsePath(args[1], "output directory");

        FeedInputDto feed = this.feedIoService.readFeed(feedPath);
        SettlementResultDto result = this.settlementService.settle(feed);

        Path outputPath = prepareOutputDirectory(outputDirectory);
        this.feedIoService.writeResult(outputPath.resolve(RESULT_FILE), result);
        this.htmlReportService.writeReport(outputPath.resolve(REPORT_FILE), result);
    }

    private static Path parsePath(String raw, String description) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("The " + description + " argument is empty");
        }
        return Path.of(raw);
    }

    private static Path prepareOutputDirectory(Path outputDirectory) {
        try {
            if (Files.exists(outputDirectory) && !Files.isDirectory(outputDirectory)) {
                throw new IllegalArgumentException("The output path is not a directory: " + outputDirectory);
            }
            Files.createDirectories(outputDirectory);
            return outputDirectory;
        } catch (java.io.IOException exception) {
            throw new java.io.UncheckedIOException(
                    "Cannot create the output directory: " + outputDirectory, exception);
        }
    }
}
