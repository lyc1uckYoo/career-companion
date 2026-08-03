package com.careercompanion.rag.knowledge.vector;

import com.careercompanion.recruitment.ai.application.AiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenAiCompatibleEmbeddingGatewayTest {

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void usesOpenAiCompatibleBatchEmbeddingContract() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode[] captured = new JsonNode[1];
        String[] authorization = new String[1];
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/embeddings", exchange -> {
            authorization[0] =
                    exchange.getRequestHeaders().getFirst("Authorization");
            captured[0] = mapper.readTree(exchange.getRequestBody());
            byte[] response = (
                    "{\"data\":["
                            + "{\"embedding\":[0.1,0.2,0.3]},"
                            + "{\"embedding\":[0.4,0.5,0.6]}"
                            + "]}"
            ).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        AiProperties properties = new AiProperties();
        properties.setBailianApiKey("test-key");
        OpenAiCompatibleEmbeddingGateway gateway =
                new OpenAiCompatibleEmbeddingGateway(
                        properties,
                        mapper,
                        "text-embedding-v4",
                        "http://127.0.0.1:"
                                + server.getAddress().getPort() + "/v1",
                        3
                );

        List<float[]> result = gateway.embed(List.of("first", "second"));

        assertThat(result).hasSize(2);
        assertThat(result.get(1)).containsExactly(0.4f, 0.5f, 0.6f);
        assertThat(captured[0].path("model").asText())
                .isEqualTo("text-embedding-v4");
        assertThat(captured[0].path("dimensions").asInt()).isEqualTo(3);
        assertThat(captured[0].path("input")).hasSize(2);
        assertThat(authorization[0]).isEqualTo("Bearer test-key");
    }
}
