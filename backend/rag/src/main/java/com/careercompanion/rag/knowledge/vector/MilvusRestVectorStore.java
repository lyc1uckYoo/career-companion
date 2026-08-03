package com.careercompanion.rag.knowledge.vector;

import com.careercompanion.rag.knowledge.ingestion.KnowledgeIngestionException;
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
public class MilvusRestVectorStore implements KnowledgeVectorStore {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String endpoint;
    private final String token;
    private final String database;
    private final String collection;
    private final int dimensions;

    public MilvusRestVectorStore(
            ObjectMapper objectMapper,
            @Value("${career-companion.rag.milvus.endpoint:http://127.0.0.1:19530}")
            String endpoint,
            @Value("${career-companion.rag.milvus.token:}") String token,
            @Value("${career-companion.rag.milvus.database:default}") String database,
            @Value("${career-companion.rag.milvus.collection:career_knowledge_chunks}")
            String collection,
            @Value("${career-companion.rag.embedding-dimensions:2048}")
            int dimensions
    ) {
        this.objectMapper = objectMapper;
        this.endpoint = trim(endpoint);
        this.token = token == null ? "" : token.trim();
        this.database = database;
        this.collection = collection;
        this.dimensions = dimensions;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public void ensureCollection() {
        JsonNode has = call(
                "/v2/vectordb/collections/has",
                Map.of("dbName", database, "collectionName", collection)
        );
        if (has.path("data").path("has").asBoolean(false)) {
            return;
        }
        call(
                "/v2/vectordb/collections/create",
                Map.of(
                        "dbName", database,
                        "collectionName", collection,
                        "schema", Map.of(
                                "autoID", false,
                                "enableDynamicField", true,
                                "fields", List.of(
                                        Map.of(
                                                "fieldName", "id",
                                                "dataType", "VarChar",
                                                "isPrimary", true,
                                                "elementTypeParams",
                                                Map.of("max_length", "64")
                                        ),
                                        Map.of(
                                                "fieldName", "vector",
                                                "dataType", "FloatVector",
                                                "isPrimary", false,
                                                "elementTypeParams",
                                                Map.of(
                                                        "dim",
                                                        Integer.toString(
                                                                dimensions)
                                                )
                                        )
                                )
                        ),
                        "indexParams", List.of(Map.of(
                                "fieldName", "vector",
                                "indexName", "vector_index",
                                "metricType", "COSINE",
                                "params", Map.of("index_type", "AUTOINDEX")
                        ))
                )
        );
    }

    @Override
    public void upsert(List<VectorRecord> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<Map<String, Object>> data = new ArrayList<>(records.size());
        for (VectorRecord record : records) {
            if (record.vector() == null || record.vector().length != dimensions) {
                throw KnowledgeIngestionException.providerFailed(
                        new IllegalArgumentException("Vector dimension mismatch")
                );
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", record.chunkId());
            row.put("vector", record.vector());
            row.put("content", record.content());
            row.putAll(record.metadata());
            data.add(row);
        }
        call(
                "/v2/vectordb/entities/upsert",
                Map.of(
                        "dbName", database,
                        "collectionName", collection,
                        "data", data
                )
        );
    }

    @Override
    public void deleteVersion(long documentVersionId) {
        deleteByFilter("documentVersionId == " + documentVersionId);
    }

    @Override
    public void deleteDocument(long documentId) {
        deleteByFilter("documentId == " + documentId);
    }

    @Override
    public List<VectorMatch> search(
            float[] vector,
            List<Long> knowledgeBaseIds,
            int limit
    ) {
        if (vector == null || vector.length != dimensions) {
            throw KnowledgeIngestionException.providerFailed(
                    new IllegalArgumentException("Vector dimension mismatch")
            );
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("dbName", database);
        payload.put("collectionName", collection);
        payload.put("data", List.of(vector));
        payload.put("annsField", "vector");
        payload.put("limit", Math.max(1, Math.min(limit, 100)));
        payload.put("outputFields", List.of(
                "id", "content", "knowledgeBaseId", "documentId",
                "documentVersionId", "chunkIndex", "documentName",
                "sourceUrl"
        ));
        payload.put("searchParams", Map.of("metricType", "COSINE"));
        if (knowledgeBaseIds != null && !knowledgeBaseIds.isEmpty()) {
            payload.put(
                    "filter",
                    "knowledgeBaseId in ["
                            + knowledgeBaseIds.stream()
                            .map(String::valueOf)
                            .reduce((left, right) -> left + "," + right)
                            .orElse("")
                            + "]"
            );
        }
        JsonNode body = call("/v2/vectordb/entities/search", payload);
        JsonNode data = body.path("data");
        if (!data.isArray()) {
            return List.of();
        }
        List<VectorMatch> matches = new ArrayList<>();
        for (JsonNode item : data) {
            String chunkId = item.path("id").asText("");
            if (chunkId.isBlank()) {
                continue;
            }
            Map<String, Object> metadata = new LinkedHashMap<>();
            copyMetadata(item, metadata, "knowledgeBaseId");
            copyMetadata(item, metadata, "documentId");
            copyMetadata(item, metadata, "documentVersionId");
            copyMetadata(item, metadata, "chunkIndex");
            copyMetadata(item, metadata, "documentName");
            copyMetadata(item, metadata, "sourceUrl");
            matches.add(new VectorMatch(
                    chunkId,
                    item.path("distance").asDouble(
                            item.path("score").asDouble(0D)),
                    item.path("content").asText(""),
                    Map.copyOf(metadata)
            ));
        }
        return List.copyOf(matches);
    }

    private void deleteByFilter(String filter) {
        call(
                "/v2/vectordb/entities/delete",
                Map.of(
                        "dbName", database,
                        "collectionName", collection,
                        "filter", filter
                )
        );
    }

    private JsonNode call(String path, Map<String, Object> payload) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(
                            URI.create(endpoint + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(payload),
                            StandardCharsets.UTF_8
                    ));
            if (!token.isBlank()) {
                builder.header("Authorization", "Bearer " + token);
            }
            HttpResponse<String> response = httpClient.send(
                    builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException(
                        "Milvus returned HTTP " + response.statusCode()
                );
            }
            JsonNode body = objectMapper.readTree(response.body());
            if (body.path("code").asInt(-1) != 0) {
                throw new IllegalStateException(
                        "Milvus error: " + body.path("message").asText()
                );
            }
            return body;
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

    private void copyMetadata(
            JsonNode source,
            Map<String, Object> target,
            String field
    ) {
        JsonNode value = source.get(field);
        if (value == null || value.isNull()) {
            return;
        }
        if (value.isIntegralNumber()) {
            target.put(field, value.asLong());
        }
        else if (value.isNumber()) {
            target.put(field, value.asDouble());
        }
        else if (value.isBoolean()) {
            target.put(field, value.asBoolean());
        }
        else {
            target.put(field, value.asText());
        }
    }

    private String trim(String value) {
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
