package com.example.rag.chat.embeddings;

import com.example.rag.chat.config.EmbeddingProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;

@Component
public class OpenAiEmbeddingService implements EmbeddingService {

    private final EmbeddingProperties properties;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    public OpenAiEmbeddingService(EmbeddingProperties properties) {
        this.properties = properties;
    }

    @Override
    public float[] embed(String text) {
        List<float[]> vectors = embedAll(List.of(text == null ? "" : text));
        return vectors.isEmpty() ? new float[properties.getDimension()] : vectors.get(0);
    }

    @Override
    public List<float[]> embedAll(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new IllegalStateException("embedding.api-key must be configured");
        }

        List<float[]> vectors = new ArrayList<>();
        int batchSize = Math.max(properties.getBatchSize(), 1);
        for (int start = 0; start < texts.size(); start += batchSize) {
            int end = Math.min(start + batchSize, texts.size());
            vectors.addAll(embedBatch(texts.subList(start, end)));
        }
        return vectors;
    }

    private List<float[]> embedBatch(List<String> texts) {
        try {
            String url = normalizeBaseUrl(properties.getBaseUrl()) + "/embeddings";
            Map<String, Object> body = Map.of(
                    "model", properties.getModel(),
                    "input", texts
            );
            String payload = mapper.writeValueAsString(body);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + properties.getApiKey())
                    .timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IllegalStateException("embedding request failed with status " + resp.statusCode() + ": " + resp.body());
            }
            JsonNode root = mapper.readTree(resp.body());
            JsonNode data = root.path("data");
            List<float[]> out = new ArrayList<>();
            if (data.isArray()) {
                for (JsonNode item : data) {
                    JsonNode vector = item.path("embedding");
                    out.add(parseVector(vector));
                }
            }
            if (out.size() != texts.size()) {
                throw new IllegalStateException("embedding response size mismatch: expected " + texts.size() + " but got " + out.size());
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException("embedding failed", e);
        }
    }

    private float[] parseVector(JsonNode vector) {
                if (vector.isArray()) {
                    float[] out = new float[vector.size()];
                    for (int i = 0; i < vector.size(); i++) {
                        out[i] = (float) vector.get(i).asDouble();
                    }
            if (properties.getDimension() > 0 && out.length != properties.getDimension()) {
                throw new IllegalStateException("embedding dimension mismatch: expected "
                        + properties.getDimension() + " but got " + out.length);
            }
                    return out;
                }
        throw new IllegalStateException("embedding vector missing");
    }

    private static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "https://api.openai.com/v1";
        }
        String value = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        if (value.endsWith("/embeddings")) {
            return value.substring(0, value.length() - "/embeddings".length());
        }
        return value;
    }
}
