package com.careercompanion.rag.knowledge.vector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MilvusRestVectorStoreTest {

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void createsCollectionUpsertsMetadataAndDeletesByVersion()
            throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        List<String> paths = new ArrayList<>();
        List<JsonNode> bodies = new ArrayList<>();
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/", exchange -> {
            paths.add(exchange.getRequestURI().getPath());
            bodies.add(mapper.readTree(exchange.getRequestBody()));
            String response = paths.size() == 1
                    ? "{\"code\":0,\"data\":{\"has\":false}}"
                    : "{\"code\":0,\"data\":{}}";
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        MilvusRestVectorStore store = new MilvusRestVectorStore(
                mapper,
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "",
                "default",
                "career_knowledge_chunks",
                3
        );

        store.ensureCollection();
        store.upsert(List.of(new KnowledgeVectorStore.VectorRecord(
                "chunk-1",
                new float[]{0.1f, 0.2f, 0.3f},
                "citation content",
                Map.of(
                        "documentId", 9L,
                        "documentVersionId", 12L,
                        "documentName", "guide.pdf",
                        "sourceUrl", "https://example.test/guide"
                )
        )));
        store.deleteVersion(12L);

        assertThat(paths).containsExactly(
                "/v2/vectordb/collections/has",
                "/v2/vectordb/collections/create",
                "/v2/vectordb/entities/upsert",
                "/v2/vectordb/entities/delete"
        );
        assertThat(bodies.get(2).at("/data/0/documentName").asText())
                .isEqualTo("guide.pdf");
        assertThat(bodies.get(1).at("/schema/fields/0/dataType").asText())
                .isEqualTo("VarChar");
        assertThat(bodies.get(1).at("/schema/fields/1/elementTypeParams/dim")
                .asText()).isEqualTo("3");
        assertThat(bodies.get(2).at("/data/0/sourceUrl").asText())
                .isEqualTo("https://example.test/guide");
        assertThat(bodies.get(3).path("filter").asText())
                .isEqualTo("documentVersionId == 12");
    }

    @Test
    void searchesWithBaseFilterAndReturnsMetadata() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        List<JsonNode> bodies = new ArrayList<>();
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/", exchange -> {
            bodies.add(mapper.readTree(exchange.getRequestBody()));
            byte[] bytes = """
                    {
                      "code":0,
                      "data":[{
                        "id":"chunk-9",
                        "distance":0.91,
                        "content":"matched text",
                        "knowledgeBaseId":7,
                        "documentId":8,
                        "documentVersionId":9,
                        "chunkIndex":2,
                        "documentName":"guide.md",
                        "sourceUrl":"https://example.test/guide"
                      }]
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        MilvusRestVectorStore store = new MilvusRestVectorStore(
                mapper,
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "",
                "default",
                "career_knowledge_chunks",
                3
        );

        List<KnowledgeVectorStore.VectorMatch> result = store.search(
                new float[]{0.1F, 0.2F, 0.3F},
                List.of(7L),
                12
        );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).chunkId()).isEqualTo("chunk-9");
        assertThat(result.get(0).score()).isEqualTo(0.91D);
        assertThat(result.get(0).metadata())
                .containsEntry("documentName", "guide.md");
        assertThat(bodies.get(0).path("filter").asText())
                .isEqualTo("knowledgeBaseId in [7]");
        assertThat(bodies.get(0).path("limit").asInt()).isEqualTo(12);
    }
}
