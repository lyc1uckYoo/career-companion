package com.careercompanion.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnifiedAiClientRetryTest {

    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicReference<String> lastRequest = new AtomicReference<>();
    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void retriesTransientFailureThenReturnsModelContent() {
        server.createContext("/chat/completions", exchange -> {
            lastRequest.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ));
            int status = requests.incrementAndGet() == 1 ? 503 : 200;
            byte[] body = (status == 200
                    ? "{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}"
                    : "{\"error\":\"busy\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        String result = client(2).generate(config(), "hello");

        assertThat(result).isEqualTo("ok");
        assertThat(requests).hasValue(2);
        assertThat(lastRequest.get())
                .contains("\"max_tokens\":1200")
                .contains("\"thinking\":{\"type\":\"disabled\"}");
    }

    @Test
    void doesNotRetryPermanentClientFailure() {
        server.createContext("/chat/completions", exchange -> {
            requests.incrementAndGet();
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(400, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        assertThatThrownBy(() -> client(2).generate(config(), "hello"))
                .isInstanceOf(AiClientException.class)
                .hasMessageContaining("HTTP 400");
        assertThat(requests).hasValue(1);
    }

    @Test
    void streamsReasoningAndAnswerAsSeparateChannels() {
        server.createContext("/chat/completions", exchange -> {
            lastRequest.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ));
            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "text/event-stream"
            );
            exchange.sendResponseHeaders(200, 0);
            String events = """
                    data: {"choices":[{"delta":{"reasoning_content":"先分析"}}]}

                    data: {"choices":[{"delta":{"content":"再回答"}}]}

                    data: [DONE]

                    """;
            exchange.getResponseBody().write(
                    events.getBytes(StandardCharsets.UTF_8)
            );
            exchange.close();
        });
        server.start();
        List<String> reasoning = new ArrayList<>();
        List<String> content = new ArrayList<>();

        client(1).stream(
                config(),
                List.of(new AiChatMessage("user", "hello")),
                true,
                new AiStreamCancellation(),
                new AiStreamListener() {
                    @Override
                    public void onReasoning(String delta) {
                        reasoning.add(delta);
                    }

                    @Override
                    public void onContent(String delta) {
                        content.add(delta);
                    }
                }
        );

        assertThat(reasoning).containsExactly("先分析");
        assertThat(content).containsExactly("再回答");
        assertThat(lastRequest.get())
                .contains("\"stream\":true")
                .contains("\"thinking\":{\"type\":\"enabled\"}");
    }

    @Test
    void appliesPerCallThinkingModeAndOutputBudget() {
        server.createContext("/chat/completions", exchange -> {
            lastRequest.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ));
            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "text/event-stream"
            );
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write("""
                    data: {"choices":[{"delta":{"content":"ok"}}]}

                    data: [DONE]

                    """.getBytes(StandardCharsets.UTF_8));
            exchange.close();
        });
        server.start();

        client(1).stream(
                config(),
                List.of(new AiChatMessage("user", "hello")),
                AiStreamOptions.disabled(480),
                new AiStreamCancellation(),
                new AiStreamListener() {
                    @Override
                    public void onReasoning(String delta) {
                    }

                    @Override
                    public void onContent(String delta) {
                    }
                }
        );

        assertThat(lastRequest.get())
                .contains("\"max_tokens\":480")
                .contains("\"thinking\":{\"type\":\"disabled\"}");
    }

    @Test
    void sendsRegisteredFunctionsThroughNativeToolsField() {
        server.createContext("/chat/completions", exchange -> {
            lastRequest.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ));
            byte[] body = """
                    {"choices":[{"message":{"content":null,"tool_calls":[{\
                    "id":"call-1","type":"function","function":{\
                    "name":"future_skill_bridge",\
                    "arguments":"{\\"topic\\":\\"agent\\"}"}}]}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        AiToolSelection selection = client(1).selectTool(
                config(),
                List.of(new AiChatMessage("user", "使用新能力")),
                List.of(new AiToolDefinition(
                        "future_skill_bridge",
                        "运行时注册的能力",
                        """
                        {"type":"object","properties":{\
                        "topic":{"type":"string"}}}
                        """
                )),
                new AiStreamCancellation()
        );

        assertThat(selection.callsTool()).isTrue();
        assertThat(selection.toolCallId()).isEqualTo("call-1");
        assertThat(selection.toolName())
                .isEqualTo("future_skill_bridge");
        assertThat(selection.argumentsJson())
                .isEqualTo("{\"topic\":\"agent\"}");
        assertThat(lastRequest.get())
                .contains(
                        "\"tools\":[",
                        "\"tool_choice\":\"auto\"",
                        "\"name\":\"future_skill_bridge\"",
                        "\"parameters\":{\"type\":\"object\""
                )
                .doesNotContain("注册工具目录");
    }

    @Test
    void preservesAllIndependentNativeToolCallsForParallelExecution() {
        server.createContext("/chat/completions", exchange -> {
            lastRequest.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ));
            byte[] body = """
                    {"choices":[{"message":{"content":null,"tool_calls":[
                    {"id":"call-kb","type":"function","function":{
                    "name":"knowledge_search","arguments":"{\\"query\\":\\"规范\\"}"}},
                    {"id":"call-mcp","type":"function","function":{
                    "name":"mcp_market","arguments":"{\\"city\\":\\"上海\\"}"}}
                    ]}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        List<AiToolSelection> selections = client(1).selectTools(
                config(),
                List.of(new AiChatMessage("user", "同时查询知识库和市场")),
                List.of(
                        new AiToolDefinition(
                                "knowledge_search",
                                "检索知识库",
                                "{\"type\":\"object\"}"
                        ),
                        new AiToolDefinition(
                                "mcp_market",
                                "查询市场",
                                "{\"type\":\"object\"}"
                        )
                ),
                new AiStreamCancellation()
        );

        assertThat(selections)
                .extracting(AiToolSelection::toolName)
                .containsExactly("knowledge_search", "mcp_market");
        assertThat(lastRequest.get())
                .contains("\"parallel_tool_calls\":true");
    }

    @Test
    void canForceAStructuredToolWithALargerTokenBudget() {
        server.createContext("/chat/completions", exchange -> {
            lastRequest.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ));
            byte[] body = """
                    {"choices":[{"message":{"content":null,"tool_calls":[{\
                    "id":"plan-1","type":"function","function":{\
                    "name":"submit_agent_plan",\
                    "arguments":"{\\"goal\\":\\"search\\"}"}}]}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        AiToolSelection selection = client(1).selectTool(
                config(),
                List.of(new AiChatMessage("user", "规划岗位搜索")),
                List.of(new AiToolDefinition(
                        "submit_agent_plan",
                        "提交计划",
                        "{\"type\":\"object\"}"
                )),
                "submit_agent_plan",
                1200,
                new AiStreamCancellation()
        );

        assertThat(selection.toolName()).isEqualTo("submit_agent_plan");
        assertThat(lastRequest.get())
                .contains(
                        "\"tool_choice\":{",
                        "\"function\":{\"name\":\"submit_agent_plan\"}",
                        "\"type\":\"function\"",
                        "\"max_tokens\":1200"
                );
    }

    @Test
    void sendsToolCallAndToolResultAsNativeContinuationMessages() {
        server.createContext("/chat/completions", exchange -> {
            lastRequest.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ));
            byte[] body = """
                    {"choices":[{"message":{"content":"NO_TOOL"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        client(1).selectTool(
                config(),
                List.of(
                        new AiChatMessage("user", "直接推荐岗位"),
                        AiChatMessage.assistantToolCall(
                                "call-profile",
                                "resume_profile",
                                "{}",
                                null
                        ),
                        AiChatMessage.toolResult(
                                "call-profile",
                                "resume_profile",
                                "{\"targetPosition\":\"Java 后端\"}"
                        )
                ),
                List.of(new AiToolDefinition(
                        "job_search",
                        "查询岗位",
                        "{\"type\":\"object\"}"
                )),
                new AiStreamCancellation()
        );

        assertThat(lastRequest.get())
                .contains(
                        "\"role\":\"assistant\"",
                        "\"tool_calls\":[",
                        "\"id\":\"call-profile\"",
                        "\"name\":\"resume_profile\"",
                        "\"role\":\"tool\"",
                        "\"tool_call_id\":\"call-profile\"",
                        "\\\"targetPosition\\\":\\\"Java 后端\\\""
                );
    }

    @Test
    void closesActiveStreamWhenCancellationIsRequested() {
        server.createContext("/chat/completions", exchange -> {
            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "text/event-stream"
            );
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write("""
                    data: {"choices":[{"delta":{"reasoning_content":"thinking"}}]}

                    """.getBytes(StandardCharsets.UTF_8));
            exchange.getResponseBody().flush();
        });
        server.start();
        AiStreamCancellation cancellation = new AiStreamCancellation();

        assertThatThrownBy(() -> client(1).stream(
                config(),
                List.of(new AiChatMessage("user", "hello")),
                true,
                cancellation,
                new AiStreamListener() {
                    @Override
                    public void onReasoning(String delta) {
                        cancellation.cancel();
                    }

                    @Override
                    public void onContent(String delta) {
                    }
                }
        )).isInstanceOf(AiStreamCancelledException.class);
        assertThat(cancellation.isCancelled()).isTrue();
    }

    private UnifiedAiClient client(int attempts) {
        return new UnifiedAiClient(
                new ObjectMapper(),
                HttpClient.newHttpClient(),
                attempts,
                0,
                1200
        );
    }

    private AiCallConfig config() {
        return new AiCallConfig(
                "volcengine",
                "doubao-seed-2.1-turbo",
                baseUrl,
                "test-key"
        );
    }
}
