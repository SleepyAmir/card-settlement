package com.settlement.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.stereotype.Service;

import com.settlement.dto.input.FeedInputDto;
import com.settlement.dto.output.SettlementResultDto;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the input feed and writes {@code result.json} with Jackson 3.
 *
 * <p>Everything is written as plain UTF-8 without a byte order mark and with all
 * numbers kept as whole numbers.</p>
 */
@Service
public class FeedIoService {

    private final JsonMapper jsonMapper;

    public FeedIoService(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public FeedInputDto readFeed(Path feedPath) {
        if (feedPath == null) {
            throw new IllegalArgumentException("The input feed path is missing");
        }
        if (!Files.isRegularFile(feedPath)) {
            throw new IllegalArgumentException("The input feed is not a file: " + feedPath);
        }
        try {
            return this.jsonMapper.readValue(feedPath.toFile(), FeedInputDto.class);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("The input feed is not valid JSON: " + feedPath, exception);
        }
    }

    public void writeResult(Path resultPath, SettlementResultDto result) {
        if (resultPath == null) {
            throw new IllegalArgumentException("The result path is missing");
        }
        try {
            Path parent = resultPath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            String json = this.jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(result);
            Files.writeString(resultPath, json + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot write the result file: " + resultPath, exception);
        }
    }
}
