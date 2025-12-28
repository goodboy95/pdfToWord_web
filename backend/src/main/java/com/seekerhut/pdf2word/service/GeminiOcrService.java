package com.seekerhut.pdf2word.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import com.seekerhut.pdf2word.exception.ApiException;
import com.seekerhut.pdf2word.model.OcrElement;
import com.seekerhut.pdf2word.model.OcrPage;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Base64;
import java.util.List;

@Service
public class GeminiOcrService {
    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;
    private final Pdf2WordProperties properties;

    public GeminiOcrService(GeminiClient geminiClient, ObjectMapper objectMapper, Pdf2WordProperties properties) {
        this.geminiClient = geminiClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public OcrPage ocrPage(BufferedImage image) throws IOException {
        String base64 = encode(image);
        String jsonPrompt = "你是PDF转Word的OCR助手。请识别图片内容并输出JSON，格式为" +
                "{\\\"elements\\\":[{\\\"type\\\":\\\"paragraph\\\",\\\"text\\\":\\\"...\\\"}," +
                "{\\\"type\\\":\\\"table\\\",\\\"rows\\\":[[\\\"cell\\\"]]}]}。" +
                "仅输出JSON，不要包含多余文字或代码块。段落合并同一行文本，表格按行输出二维数组，保持原顺序。";
        String plainPrompt = "请识别图片中的文字内容，按阅读顺序输出纯文本，段落之间用换行分隔。";

        String imageModel = properties.getGemini().getImageModel();
        String defaultModel = properties.getGemini().getModel();
        String primaryModel = isFilled(imageModel) ? imageModel : null;
        String secondaryModel = null;
        if (primaryModel != null && isFilled(defaultModel) && !defaultModel.equals(primaryModel)) {
            secondaryModel = defaultModel;
        }

        ApiException lastException = null;
        OcrPage page;
        try {
            String result = geminiClient.request(jsonPrompt, base64, primaryModel);
            page = parseResult(result);
        } catch (ApiException ex) {
            lastException = ex;
            page = null;
        }
        if (!isEmpty(page)) {
            return page;
        }

        if (secondaryModel != null) {
            try {
                String result = geminiClient.request(jsonPrompt, base64, secondaryModel);
                page = parseResult(result);
            } catch (ApiException ex) {
                lastException = ex;
                page = null;
            }
            if (!isEmpty(page)) {
                return page;
            }
        }

        OcrPage plainPage;
        try {
            String result = geminiClient.request(plainPrompt, base64, primaryModel);
            plainPage = textFallback(result);
        } catch (ApiException ex) {
            lastException = ex;
            plainPage = null;
        }
        if (!isEmpty(plainPage)) {
            return plainPage;
        }
        if (secondaryModel != null) {
            try {
                String result = geminiClient.request(plainPrompt, base64, secondaryModel);
                plainPage = textFallback(result);
            } catch (ApiException ex) {
                lastException = ex;
                plainPage = null;
            }
            if (!isEmpty(plainPage)) {
                return plainPage;
            }
        }

        if (lastException != null) {
            throw lastException;
        }
        throw new ApiException("E_OCR_EMPTY", "OCR结果为空");
    }

    private String encode(BufferedImage image) throws IOException {
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage rgbImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        rgbImage.setRGB(0, 0, width, height, pixels, 0, width);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            ImageIO.write(rgbImage, "jpeg", outputStream);
            return Base64.getEncoder().encodeToString(outputStream.toByteArray());
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(outputStream)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(0.9f);
            }
            writer.write(null, new IIOImage(rgbImage, null, null), param);
        } finally {
            writer.dispose();
        }
        return Base64.getEncoder().encodeToString(outputStream.toByteArray());
    }

    private String extractJson(String content) {
        String trimmed = content.trim();
        int firstBrace = trimmed.indexOf('{');
        int lastBrace = trimmed.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return trimmed.substring(firstBrace, lastBrace + 1);
        }
        return trimmed;
    }

    private OcrPage parseResult(String result) {
        String json = extractJson(result);
        try {
            OcrPage page = objectMapper.readValue(json, OcrPage.class);
            if (page.getElements() == null || page.getElements().isEmpty()) {
                return textFallback(result);
            }
            for (OcrElement element : page.getElements()) {
                if (element.getType() == null) {
                    element.setType("paragraph");
                }
            }
            return page;
        } catch (Exception ex) {
            return textFallback(result);
        }
    }

    private boolean isEmpty(OcrPage page) {
        if (page == null || page.getElements() == null || page.getElements().isEmpty()) {
            return true;
        }
        return page.getElements().stream().allMatch(el -> {
            if ("table".equalsIgnoreCase(el.getType())) {
                if (el.getRows() != null && !el.getRows().isEmpty()) {
                    return false;
                }
            }
            String text = el.getText();
            return text == null || text.trim().isEmpty();
        });
    }

    private OcrPage textFallback(String content) {
        OcrPage page = new OcrPage();
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            OcrElement element = new OcrElement();
            element.setType("paragraph");
            element.setText("");
            page.setElements(List.of(element));
            return page;
        }
        String[] lines = text.split("\\r?\\n");
        List<OcrElement> elements = new java.util.ArrayList<>();
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            OcrElement element = new OcrElement();
            element.setType("paragraph");
            element.setText(trimmed);
            elements.add(element);
        }
        if (elements.isEmpty()) {
            OcrElement element = new OcrElement();
            element.setType("paragraph");
            element.setText(text);
            elements.add(element);
        }
        page.setElements(elements);
        return page;
    }

    private boolean isFilled(String value) {
        return value != null && !value.isBlank();
    }
}
