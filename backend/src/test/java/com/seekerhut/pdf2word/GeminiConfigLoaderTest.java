package com.seekerhut.pdf2word;

import com.seekerhut.pdf2word.config.GeminiConfigLoader;
import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class GeminiConfigLoaderTest {
    @Test
    void loadConfigFile() throws IOException {
        Path temp = Files.createTempFile("gemini", ".txt");
        Files.writeString(temp, "Base URL: http://example.com/v1\nAPI Key: key123\nModel Name: model-x\n");

        Pdf2WordProperties properties = new Pdf2WordProperties();
        properties.getGemini().setConfigFile(temp.toString());

        GeminiConfigLoader loader = new GeminiConfigLoader(properties);
        loader.load();

        assertEquals("http://example.com/v1", properties.getGemini().getBaseUrl());
        assertEquals("key123", properties.getGemini().getApiKey());
        assertEquals("model-x", properties.getGemini().getModel());
    }
}
