package com.careercompanion.rag.knowledge.vector;

import com.careercompanion.rag.knowledge.ingestion.KnowledgeIngestionException;
import com.careercompanion.recruitment.ai.application.AiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@Profile("identity")
public class OpenAiCompatibleEmbeddingGateway implements EmbeddingGateway {

    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String model;
    private final String baseUrl;
    private final int dimensions;

    public OpenAiCompatibleEmbeddingGateway(
            AiProperties aiProperties,
            ObjectMapper objectMapper,
            @Value("${career-companion.rag.embedding-model:text-embedding-v4}")
            String model,
            @Value("${career-companion.rag.embedding-base-url:https://dashscope.aliyuncs.com/compatible-mode/v1}")
            String baseUrl,
            @Value("${career-companion.rag.embedding-dimensions:2048}")
            int dimensions
    ) {
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;
        this.model = model;
        this.baseUrl = baseUrl;
        this.dimensions = dimensions;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        try {
            String apiKey = aiProperties.getBailianApiKey();
            if (apiKey == null || apiKey.isBlank()) {
                throw new IllegalStateException(
                        "Bailian embedding API key is not configured");
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model);
            payload.put("input", texts);
            payload.put("dimensions", dimensions);
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create(embeddingEndpoint(baseUrl)))
                    .timeout(Duration.ofSeconds(60))
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(payload),
                            StandardCharsets.UTF_8
                    ))
                    .build();
            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException(
                        "Embedding provider returned HTTP " + response.statusCode()
                );
            }
            JsonNode data = objectMapper.readTree(response.body()).path("data");
            if (!data.isArray() || data.size() != texts.size()) {
                throw new IllegalStateException("Embedding count mismatch");
            }
            List<float[]> result = new ArrayList<>(data.size());
            for (JsonNode item : data) {
                JsonNode vector = item.path("embedding");
                if (!vector.isArray() || vector.size() != dimensions) {
                    throw new IllegalStateException("Embedding dimension mismatch");
                }
                float[] values = new float[dimensions];
                for (int i = 0; i < dimensions; i++) {
                    values[i] = (float) vector.get(i).asDouble();
                }
                result.add(values);
            }
            return List.copyOf(result);
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw KnowledgeIngestionException.providerFailed(exception);
        }
        catch (Exception exception) {
            if (exception instanceof KnowledgeIngestionException ingestion) {
                throw ingestion;
            }
            throw KnowledgeIngestionException.providerFailed(exception);
        }
    }

    private String embeddingEndpoint(String baseUrl) {
        String base = baseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.endsWith("/chat/completions")) {
            return base.substring(0, base.length() - "/chat/completions".length())
                    + "/embeddings";
        }
        return base.endsWith("/embeddings") ? base : base + "/embeddings";
    }
}
