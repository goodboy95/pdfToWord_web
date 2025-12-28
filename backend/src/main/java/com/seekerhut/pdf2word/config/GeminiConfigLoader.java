package com.seekerhut.pdf2word.config;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Component
public class GeminiConfigLoader {
    private final Pdf2WordProperties properties;

    public GeminiConfigLoader(Pdf2WordProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void load() {
        Pdf2WordProperties.Gemini gemini = properties.getGemini();
        if (isFilled(gemini.getBaseUrl()) && isFilled(gemini.getApiKey()) && isFilled(gemini.getModel())) {
            return;
        }
        String configFile = gemini.getConfigFile();
        if (configFile == null || configFile.isBlank()) {
            return;
        }
        Path path = Path.of(configFile);
        if (!Files.exists(path)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.startsWith("Base URL:")) {
                    gemini.setBaseUrl(trimmed.substring("Base URL:".length()).trim());
                } else if (trimmed.startsWith("API Key:")) {
                    gemini.setApiKey(trimmed.substring("API Key:".length()).trim());
                } else if (trimmed.startsWith("Model Name:")) {
                    gemini.setModel(trimmed.substring("Model Name:".length()).trim());
                }
            }
        } catch (IOException ignored) {
            // If config file is missing/unreadable, properties will remain empty.
        }
    }

    private boolean isFilled(String value) {
        return value != null && !value.isBlank();
    }
}
