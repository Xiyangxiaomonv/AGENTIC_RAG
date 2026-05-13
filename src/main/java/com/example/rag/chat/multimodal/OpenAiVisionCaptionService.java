package com.example.rag.chat.multimodal;

import com.example.rag.chat.config.LlmProperties;
import com.example.rag.chat.config.MultimodalProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class OpenAiVisionCaptionService implements VisionCaptionService {

    private final LlmProperties llmProperties;
    private final MultimodalProperties multimodalProperties;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    public OpenAiVisionCaptionService(LlmProperties llmProperties, MultimodalProperties multimodalProperties) {
        this.llmProperties = llmProperties;
        this.multimodalProperties = multimodalProperties;
    }

    @Override
    public String describeImage(MultipartFile file, String prompt) {
        if (file == null || file.isEmpty()) {
            return "";
        }
        if (!multimodalProperties.isVisionEnabled()) {
            return "";
        }
        if (llmProperties.getApiKey() == null || llmProperties.getApiKey().isBlank()) {
            return "";
        }

        String baseUrl = normalizeBaseUrl(llmProperties.getBaseUrl());
        String contentType = file.getContentType() == null ? "image/png" : file.getContentType();
        String imageBase64;
        try {
            imageBase64 = Base64.getEncoder().encodeToString(file.getBytes());
        } catch (Exception exception) {
            return "";
        }
        String dataUrl = "data:" + contentType + ";base64," + imageBase64;

        Map<String, Object> body = Map.of(
                "model", multimodalProperties.getVisionModel(),
                "messages", List.of(
                        Map.of(
                                "role", "user",
                                "content", List.of(
                                        Map.of("type", "text", "text", prompt == null || prompt.isBlank() ? multimodalProperties.getVisionPrompt() : prompt),
                                        Map.of("type", "image_url", "image_url", Map.of("url", dataUrl))
                                )
                        )
                ),
                "temperature", 0.0
        );

        int retries = Math.max(multimodalProperties.getVisionMaxRetries(), 0);
        for (int attempt = 0; attempt <= retries; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl + "/chat/completions"))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + llmProperties.getApiKey())
                        .timeout(Duration.ofSeconds(Math.max(multimodalProperties.getVisionTimeoutSeconds(), 1)))
                        .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    return extractText(response.body());
                }

                if (!isRetryable(response.statusCode()) || attempt == retries) {
                    return "";
                }
            } catch (Exception exception) {
                if (attempt == retries) {
                    return "";
                }
            }

            long backoffMs = Math.max(multimodalProperties.getVisionRetryBackoffMs(), 0L) * (attempt + 1L);
            if (backoffMs > 0L) {
                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    return "";
                }
            }
        }
        return "";
    }

    private static boolean isRetryable(int statusCode) {
        return statusCode == 408 || statusCode == 429 || statusCode >= 500;
    }

    private static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "https://api.openai.com/v1";
        }
        String v = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        if (v.endsWith("/chat/completions")) {
            return v.substring(0, v.length() - "/chat/completions".length());
        }
        return v;
    }

    private String extractText(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                return "";
            }
            JsonNode content = choices.get(0).path("message").path("content");
            if (content.isTextual()) {
                return content.asText("").trim();
            }
            if (content.isArray()) {
                StringBuilder sb = new StringBuilder();
                for (JsonNode item : content) {
                    String text = item.path("text").asText("").trim();
                    if (!text.isBlank()) {
                        if (!sb.isEmpty()) {
                            sb.append('\n');
                        }
                        sb.append(text);
                    }
                }
                return sb.toString();
            }
            return "";
        } catch (Exception e) {
            return "";
        }
    }
}
