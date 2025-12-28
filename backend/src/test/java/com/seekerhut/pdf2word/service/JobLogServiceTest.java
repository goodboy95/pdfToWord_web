package com.seekerhut.pdf2word.service;

import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class JobLogServiceTest {
    @Test
    void appendAndReadLogs() throws Exception {
        Path root = Files.createTempDirectory("pdf2word-logs");

        Pdf2WordProperties properties = new Pdf2WordProperties();
        properties.getStorage().setRoot(root.toString());
        properties.getStorage().setUploads(root.resolve("uploads").toString());
        properties.getStorage().setOutputs(root.resolve("outputs").toString());
        properties.getStorage().setPreviews(root.resolve("previews").toString());
        properties.getStorage().setJobs(root.resolve("jobs").toString());
        properties.getStorage().setLogs(root.resolve("logs").toString());

        StorageService storageService = new StorageService(properties);
        storageService.init();

        JobLogService logService = new JobLogService(storageService);
        logService.append("job-1", "info", "first line");
        logService.append("job-1", "warn", "second line");

        List<String> logs = logService.read("job-1", 10);
        assertEquals(2, logs.size());
        assertTrue(logs.get(0).contains("first line"));
        assertTrue(logs.get(1).contains("second line"));
    }
}
