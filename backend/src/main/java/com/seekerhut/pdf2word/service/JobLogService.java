package com.seekerhut.pdf2word.service;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

@Service
public class JobLogService {
    private static final int DEFAULT_LIMIT = 200;
    private final StorageService storageService;

    public JobLogService(StorageService storageService) {
        this.storageService = storageService;
    }

    public void append(String jobId, String level, String message) {
        if (jobId == null || jobId.isBlank()) {
            return;
        }
        String safeLevel = level == null || level.isBlank() ? "INFO" : level.trim().toUpperCase();
        String safeMessage = message == null ? "" : message.trim();
        String line = "[" + Instant.now() + "] [" + safeLevel + "] " + safeMessage + System.lineSeparator();
        Path logPath = logPath(jobId);
        try {
            Files.writeString(logPath, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }

    public List<String> read(String jobId, Integer limit) {
        Path logPath = logPath(jobId);
        if (jobId == null || jobId.isBlank() || !Files.exists(logPath)) {
            return Collections.emptyList();
        }
        try {
            List<String> lines = Files.readAllLines(logPath, StandardCharsets.UTF_8);
            int size = lines.size();
            int safeLimit = limit == null || limit <= 0 ? DEFAULT_LIMIT : limit;
            if (size <= safeLimit) {
                return lines;
            }
            return lines.subList(size - safeLimit, size);
        } catch (IOException ex) {
            return Collections.emptyList();
        }
    }

    public void delete(String jobId) {
        if (jobId == null || jobId.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(logPath(jobId));
        } catch (IOException ignored) {
        }
    }

    private Path logPath(String jobId) {
        return storageService.getLogsDir().resolve(jobId + ".log");
    }
}
