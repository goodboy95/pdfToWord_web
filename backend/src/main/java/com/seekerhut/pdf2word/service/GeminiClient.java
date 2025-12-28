package com.seekerhut.pdf2word.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.seekerhut.pdf2word.config.Pdf2WordProperties;
import com.seekerhut.pdf2word.exception.ApiException;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

@Service
public class GeminiClient {
    private static final MediaType JSON = MediaType.parse("application/json");
    private final Pdf2WordProperties properties;
    private final ObjectMapper objectMapper;

    public GeminiClient(Pdf2WordProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public String request(String prompt, String base64Image) {
        return request(prompt, base64Image, null);
    }

    public String request(String prompt, String base64Image, String modelOverride) {
        Pdf2WordProperties.Gemini gemini = properties.getGemini();
        if (gemini.getBaseUrl() == null || gemini.getBaseUrl().isBlank()
                || gemini.getApiKey() == null || gemini.getApiKey().isBlank()
                || gemini.getModel() == null || gemini.getModel().isBlank()) {
            throw new ApiException("E_GEMINI_CONFIG", "Gemini配置缺失");
        }
        String endpoint = gemini.getBaseUrl();
        if (!endpoint.endsWith("/")) {
            endpoint = endpoint + "/";
        }
        endpoint = endpoint + "chat/completions";

        ObjectNode root = objectMapper.createObjectNode();
        String model = modelOverride != null && !modelOverride.isBlank()
                ? modelOverride
                : gemini.getModel();
        root.put("model", model);
        ArrayNode messages = root.putArray("messages");
        ObjectNode user = messages.addObject();
        user.put("role", "user");
        ArrayNode content = user.putArray("content");
        content.addObject()
                .put("type", "text")
                .put("text", prompt);
        ObjectNode imageNode = content.addObject();
        imageNode.put("type", "image_url");
        ObjectNode imageUrl = imageNode.putObject("image_url");
        imageUrl.put("url", "data:image/jpeg;base64," + base64Image);
        root.put("temperature", 0.1);
        root.put("max_tokens", 4096);
        root.put("stream", false);

        Duration timeout = Duration.ofSeconds(gemini.getTimeoutSeconds());
        OkHttpClient client = new OkHttpClient.Builder()
                .callTimeout(timeout)
                .connectTimeout(timeout)
                .readTimeout(timeout)
                .writeTimeout(timeout)
                .protocols(List.of(Protocol.HTTP_1_1))
                .build();
        int maxAttempts = Math.max(1, gemini.getMaxRetryCount());
        String payload = root.toString();
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            Request request = new Request.Builder()
                    .url(endpoint)
                    .addHeader("Authorization", "Bearer " + gemini.getApiKey())
                    .post(RequestBody.create(payload, JSON))
                    .build();
            try (Response response = client.newCall(request).execute()) {
                int statusCode = response.code();
                String body = response.body() == null ? "" : response.body().string();
                if (!response.isSuccessful()) {
                    if (shouldRetry(statusCode) && attempt < maxAttempts) {
                        backoff(attempt, gemini.getBackoffBaseMs());
                        continue;
                    }
                    throw new ApiException("E_GEMINI_CALL", "Gemini调用失败");
                }
                if (body.isBlank()) {
                    return "";
                }
                JsonNode node = objectMapper.readTree(body);
                JsonNode errorNode = node.path("error");
                if (!errorNode.isMissingNode() && !errorNode.isNull()) {
                    String message = errorNode.path("message").asText("Gemini调用失败");
                    throw new ApiException("E_GEMINI_RESPONSE", message);
                }
                return extractContent(node);
            } catch (IOException ex) {
                if (attempt < maxAttempts) {
                    backoff(attempt, gemini.getBackoffBaseMs());
                    continue;
                }
                throw new ApiException("E_GEMINI_CALL", "Gemini调用失败");
            }
        }
        return "";
    }

    private String extractContent(JsonNode node) {
        JsonNode contentNode = node.path("choices").path(0).path("message").path("content");
        if (contentNode.isMissingNode() || contentNode.isNull()) {
            return "";
        }
        if (contentNode.isTextual()) {
            return contentNode.asText();
        }
        if (contentNode.isArray()) {
            StringBuilder builder = new StringBuilder();
            for (JsonNode part : contentNode) {
                JsonNode textNode = part.path("text");
                if (textNode.isTextual()) {
                    builder.append(textNode.asText());
                }
            }
            return builder.toString();
        }
        return contentNode.asText();
    }

    private boolean shouldRetry(int statusCode) {
        return statusCode == 408 || statusCode == 409 || statusCode == 425
                || statusCode == 429 || statusCode == 500 || statusCode == 502
                || statusCode == 503 || statusCode == 504;
    }

    private void backoff(int attempt, int baseMs) {
        int safeBase = Math.max(0, baseMs);
        long delay = safeBase * (1L << Math.max(0, attempt - 1));
        long capped = Math.min(delay, 10_000L);
        try {
            Thread.sleep(capped);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
