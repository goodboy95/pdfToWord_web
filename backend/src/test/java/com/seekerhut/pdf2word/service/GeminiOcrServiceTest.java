package com.seekerhut.pdf2word.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import com.seekerhut.pdf2word.exception.ApiException;
import com.seekerhut.pdf2word.model.OcrPage;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GeminiOcrServiceTest {

    @Test
    void shouldUsePlainTextFallbackWhenJsonEmpty() throws Exception {
        GeminiClient geminiClient = Mockito.mock(GeminiClient.class);
        Pdf2WordProperties properties = new Pdf2WordProperties();
        properties.getGemini().setImageModel("image-model");
        properties.getGemini().setModel("image-model");

        when(geminiClient.request(anyString(), anyString(), anyString()))
                .thenReturn("", "line1\nline2");

        GeminiOcrService service = new GeminiOcrService(geminiClient, new ObjectMapper(), properties);
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);

        OcrPage page = service.ocrPage(image);

        assertEquals(2, page.getElements().size());
        assertEquals("line1", page.getElements().get(0).getText());
        assertEquals("line2", page.getElements().get(1).getText());
        verify(geminiClient, times(2)).request(anyString(), anyString(), eq("image-model"));
    }

    @Test
    void shouldThrowWhenAllAttemptsEmpty() {
        GeminiClient geminiClient = Mockito.mock(GeminiClient.class);
        Pdf2WordProperties properties = new Pdf2WordProperties();
        properties.getGemini().setImageModel("image-model");
        properties.getGemini().setModel("image-model");

        when(geminiClient.request(anyString(), anyString(), anyString())).thenReturn("", "");

        GeminiOcrService service = new GeminiOcrService(geminiClient, new ObjectMapper(), properties);
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);

        ApiException ex = assertThrows(ApiException.class, () -> service.ocrPage(image));
        assertEquals("E_OCR_EMPTY", ex.getCode());
    }
}
