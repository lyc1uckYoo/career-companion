package com.careercompanion.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class UnifiedAiClient implements AiClient {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(60);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final int maxAttempts;
    private final long retryBackoffMs;
    private final int maxOutputTokens;

    @Autowired
    public UnifiedAiClient(
            ObjectMapper objectMapper,
            @Value("${career-companion.ai.retry.max-attempts:2}")
            int maxAttempts,
            @Value("${career-companion.ai.retry.backoff-ms:300}")
            long retryBackoffMs,
            @Value("${career-companion.ai.max-output-tokens:1200}")
            int maxOutputTokens
    ) {
        this(
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .build(),
                maxAttempts,
                retryBackoffMs,
                maxOutputTokens
        );
    }

    UnifiedAiClient(
            ObjectMapper objectMapper,
            HttpClient httpClient,
            int maxAttempts,
            long retryBackoffMs,
            int maxOutputTokens
    ) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.retryBackoffMs = Math.max(0, retryBackoffMs);
        this.maxOutputTokens = Math.max(128, maxOutputTokens);
    }

    @Override
    public String generate(AiCallConfig config, String prompt) {
        try {
            return switch (config.provider()) {
                case "bailian", "volcengine" ->
                        callOpenAiCompatible(config, prompt);
                default -> throw new AiClientException("Unsupported AI provider");
            };
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiClientException("AI request was interrupted", exception);
        }
        catch (IOException exception) {
            throw new AiClientException("AI provider is unavailable", exception);
        }
    }

    @Override
    public AiToolSelection selectTool(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            AiStreamCancellation cancellation
    ) {
        List<AiToolSelection> selections = selectTools(
                config, messages, tools, cancellation
        );
        return selections.isEmpty()
                ? new AiToolSelection(null, null, null, null)
                : selections.get(0);
    }

    @Override
    public List<AiToolSelection> selectTools(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            AiStreamCancellation cancellation
    ) {
        if (!"bailian".equals(config.provider())
                && !"volcengine".equals(config.provider())) {
            throw new AiClientException("Unsupported AI provider");
        }
        cancellation.throwIfCancelled();
        try {
            String url = openAiEndpoint(config.baseUrl());
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("model", config.modelName());
            request.put(
                    "messages",
                    messages.stream().map(this::openAiMessage).toList()
            );
            request.put(
                    "tools",
                    tools.stream().map(this::openAiTool).toList()
            );
            request.put("tool_choice", "auto");
            request.put("parallel_tool_calls", true);
            request.put("max_tokens", 512);
            if ("bailian".equals(config.provider())) {
                request.put("enable_thinking", false);
            }
            else {
                request.put("thinking", Map.of("type", "disabled"));
            }
            JsonNode message = send(
                    url,
                    config.apiKey(),
                    json(request)
            ).at("/choices/0/message");
            JsonNode calls = message.path("tool_calls");
            if (!calls.isArray() || calls.isEmpty()) {
                return List.of(new AiToolSelection(
                        null,
                        null,
                        null,
                        text(message.get("content"))
                ));
            }
            java.util.ArrayList<AiToolSelection> result =
                    new java.util.ArrayList<>();
            for (JsonNode toolCall : calls) {
                JsonNode function = toolCall.path("function");
                if (!function.isObject()
                        || !function.path("name").isTextual()) {
                    continue;
                }
                result.add(new AiToolSelection(
                        text(toolCall.get("id")),
                        function.path("name").asText(),
                        function.path("arguments").isTextual()
                                ? function.path("arguments").asText()
                                : "{}",
                        text(message.get("content"))
                ));
            }
            return List.copyOf(result);
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiStreamCancelledException();
        }
        catch (IOException exception) {
            if (cancellation.isCancelled()) {
                throw new AiStreamCancelledException();
            }
            throw new AiClientException(
                    "AI provider is unavailable",
                    exception
            );
        }
    }

    @Override
    public AiToolSelection selectTool(
            AiCallConfig config,
            List<AiChatMessage> messages,
            List<AiToolDefinition> tools,
            String requiredToolName,
            int maxTokens,
            AiStreamCancellation cancellation
    ) {
        if (!"bailian".equals(config.provider())
                && !"volcengine".equals(config.provider())) {
            throw new AiClientException("Unsupported AI provider");
        }
        if (maxTokens < 1) {
            throw new IllegalArgumentException(
                    "maxTokens must be positive"
            );
        }
        cancellation.throwIfCancelled();
        try {
            String url = openAiEndpoint(config.baseUrl());
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("model", config.modelName());
            request.put(
                    "messages",
                    messages.stream()
                            .map(this::openAiMessage)
                            .toList()
            );
            request.put(
                    "tools",
                    tools.stream()
                            .map(this::openAiTool)
                            .toList()
            );
            request.put(
                    "tool_choice",
                    requiredToolName == null
                            || requiredToolName.isBlank()
                            ? "auto"
                            : Map.of(
                                    "type",
                                    "function",
                                    "function",
                                    Map.of("name", requiredToolName)
                            )
            );
            request.put("max_tokens", maxTokens);
            if ("bailian".equals(config.provider())) {
                request.put("enable_thinking", false);
            }
            else {
                request.put(
                        "thinking",
                        Map.of("type", "disabled")
                );
            }
            JsonNode response = send(
                    url,
                    config.apiKey(),
                    json(request)
            );
            cancellation.throwIfCancelled();
            JsonNode message = response.at("/choices/0/message");
            JsonNode toolCall = message.at("/tool_calls/0");
            JsonNode function = toolCall.path("function");
            if (function.isObject()
                    && function.path("name").isTextual()) {
                return new AiToolSelection(
                        text(toolCall.get("id")),
                        function.path("name").asText(),
                        function.path("arguments").isTextual()
                                ? function.path("arguments").asText()
                                : "{}",
                        text(message.get("content"))
                );
            }
            return new AiToolSelection(
                    null,
                    null,
                    null,
                    text(message.get("content"))
            );
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiStreamCancelledException();
        }
        catch (IOException exception) {
            if (cancellation.isCancelled()) {
                throw new AiStreamCancelledException();
            }
            throw new AiClientException(
                    "AI provider is unavailable",
                    exception
            );
        }
    }

    @Override
    public void stream(
            AiCallConfig config,
            List<AiChatMessage> messages,
            boolean deepThinking,
            AiStreamCancellation cancellation,
            AiStreamListener listener
    ) {
        stream(
                config,
                messages,
                deepThinking
                        ? AiStreamOptions.enabled(maxOutputTokens)
                        : AiStreamOptions.disabled(maxOutputTokens),
                cancellation,
                listener
        );
    }

    @Override
    public void stream(
            AiCallConfig config,
            List<AiChatMessage> messages,
            AiStreamOptions options,
            AiStreamCancellation cancellation,
            AiStreamListener listener
    ) {
        if (!"bailian".equals(config.provider())
                && !"volcengine".equals(config.provider())) {
            throw new AiClientException("Unsupported AI provider");
        }
        try {
            streamOpenAiCompatible(
                    config,
                    messages,
                    options,
                    cancellation,
                    listener
            );
        }
        catch (AiStreamCancelledException exception) {
            throw exception;
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiStreamCancelledException();
        }
        catch (IOException exception) {
            if (cancellation.isCancelled()) {
                throw new AiStreamCancelledException();
            }
            throw new AiClientException("AI provider is unavailable", exception);
        }
    }

    private String callOpenAiCompatible(
            AiCallConfig config,
            String prompt
    ) throws IOException, InterruptedException {
        String url = openAiEndpoint(config.baseUrl());
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", config.modelName());
        request.put("messages", List.of(
                Map.of("role", "system", "content",
                        "请严格按用户要求输出，不要添加无关说明。"),
                Map.of("role", "user", "content", prompt)
        ));
        request.put("max_tokens", maxOutputTokens);
        if ("volcengine".equals(config.provider())) {
            request.put("thinking", Map.of("type", "disabled"));
        }
        String body = json(request);
        JsonNode response = send(url, config.apiKey(), body);
        JsonNode content = response.at("/choices/0/message/content");
        if (!content.isTextual()) {
            throw new AiClientException("AI provider returned no result");
        }
        return cleanModelText(content.asText());
    }

    private Map<String, Object> openAiTool(
            AiToolDefinition tool
    ) {
        try {
            return Map.of(
                    "type",
                    "function",
                    "function",
                    Map.of(
                            "name",
                            tool.name(),
                            "description",
                            tool.description(),
                            "parameters",
                            objectMapper.readTree(
                                    tool.inputSchemaJson()
                            )
                    )
            );
        }
        catch (JsonProcessingException exception) {
            throw new AiClientException(
                    "AI tool schema is invalid",
                    exception
            );
        }
    }

    private Map<String, Object> openAiMessage(
            AiChatMessage message
    ) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("role", message.role());
        if (message.hasToolCall()) {
            result.put(
                    "content",
                    message.content() == null
                            ? null
                            : message.content()
            );
            result.put(
                    "tool_calls",
                    List.of(Map.of(
                            "id",
                            message.toolCallId(),
                            "type",
                            "function",
                            "function",
                            Map.of(
                                    "name",
                                    message.toolName(),
                                    "arguments",
                                    message.toolArgumentsJson() == null
                                            ? "{}"
                                            : message.toolArgumentsJson()
                            )
                    ))
            );
            return result;
        }
        if ("tool".equals(message.role())) {
            result.put("tool_call_id", message.toolCallId());
            result.put("name", message.toolName());
        }
        result.put(
                "content",
                message.content() == null ? "" : message.content()
        );
        return result;
    }

    private void streamOpenAiCompatible(
            AiCallConfig config,
            List<AiChatMessage> messages,
            AiStreamOptions options,
            AiStreamCancellation cancellation,
            AiStreamListener listener
    ) throws IOException, InterruptedException {
        String url = openAiEndpoint(config.baseUrl());
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", config.modelName());
        request.put(
                "messages",
                messages.stream()
                        .map(this::openAiMessage)
                        .toList()
        );
        request.put(
                "max_tokens",
                Math.min(maxOutputTokens, options.maxOutputTokens())
        );
        request.put("stream", true);
        if ("bailian".equals(config.provider())) {
            request.put(
                    "enable_thinking",
                    options.thinkingMode() != AiThinkingMode.DISABLED
            );
        }
        else if ("volcengine".equals(config.provider())) {
            request.put(
                    "thinking",
                    Map.of(
                            "type",
                            options.thinkingMode()
                                    .name()
                                    .toLowerCase()
                    )
            );
        }

        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "text/event-stream")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json(request)));
        if (config.apiKey() != null && !config.apiKey().isBlank()) {
            builder.header("Authorization", "Bearer " + config.apiKey());
        }

        boolean emittedContent = false;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            cancellation.throwIfCancelled();
            try {
                HttpResponse<InputStream> response = httpClient.send(
                        builder.build(),
                        HttpResponse.BodyHandlers.ofInputStream()
                );
                if (response.statusCode() < 200
                        || response.statusCode() >= 300) {
                    response.body().close();
                    if (!transientStatus(response.statusCode())
                            || attempt == maxAttempts) {
                        throw new AiClientException(
                                "AI provider returned HTTP "
                                        + response.statusCode()
                        );
                    }
                    pauseBeforeRetry();
                    continue;
                }

                InputStream input = response.body();
                cancellation.attach(input);
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(input, StandardCharsets.UTF_8)
                )) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        cancellation.throwIfCancelled();
                        StreamDelta delta = parseStreamDelta(line);
                        if (delta == null) {
                            continue;
                        }
                        if (!delta.reasoning().isEmpty()) {
                            emittedContent = true;
                            listener.onReasoning(delta.reasoning());
                        }
                        if (!delta.content().isEmpty()) {
                            emittedContent = true;
                            listener.onContent(delta.content());
                        }
                    }
                }
                finally {
                    cancellation.detach(input);
                }
                return;
            }
            catch (AiStreamCancelledException exception) {
                throw exception;
            }
            catch (IOException exception) {
                if (cancellation.isCancelled()) {
                    throw new AiStreamCancelledException();
                }
                if (emittedContent || attempt == maxAttempts) {
                    throw exception;
                }
                pauseBeforeRetry();
            }
        }
        throw new AiClientException("AI provider is unavailable");
    }

    private StreamDelta parseStreamDelta(String line) {
        if (line == null || !line.startsWith("data:")) {
            return null;
        }
        String data = line.substring(5).trim();
        if (data.isEmpty() || "[DONE]".equals(data)) {
            return null;
        }
        try {
            JsonNode delta = objectMapper.readTree(data)
                    .at("/choices/0/delta");
            if (!delta.isObject()) {
                return null;
            }
            return new StreamDelta(
                    text(delta.get("reasoning_content")),
                    text(delta.get("content"))
            );
        }
        catch (JsonProcessingException exception) {
            throw new AiClientException(
                    "AI provider returned an invalid stream event",
                    exception
            );
        }
    }

    private String text(JsonNode node) {
        return node != null && node.isTextual() ? node.asText() : "";
    }

    private record StreamDelta(
            String reasoning,
            String content
    ) {
    }

    private JsonNode send(
            String url,
            String bearerToken,
            String body
    ) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (bearerToken != null && !bearerToken.isBlank()) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        HttpRequest request = builder.build();
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                HttpResponse<String> response = httpClient.send(
                        request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
                );
                if (response.statusCode() >= 200
                        && response.statusCode() < 300) {
                    return objectMapper.readTree(response.body());
                }
                if (!transientStatus(response.statusCode())
                        || attempt == maxAttempts) {
                    throw new AiClientException(
                            "AI provider returned HTTP "
                                    + response.statusCode()
                    );
                }
            }
            catch (IOException exception) {
                if (attempt == maxAttempts) {
                    throw exception;
                }
            }
            pauseBeforeRetry();
        }
        throw new AiClientException("AI provider is unavailable");
    }

    private boolean transientStatus(int status) {
        return status == 429 || status >= 500;
    }

    private void pauseBeforeRetry() throws InterruptedException {
        if (retryBackoffMs > 0) {
            Thread.sleep(retryBackoffMs);
        }
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        }
        catch (JsonProcessingException exception) {
            throw new AiClientException("Unable to create AI request", exception);
        }
    }

    private String openAiEndpoint(String baseUrl) {
        String base = trimTrailingSlash(baseUrl);
        return base.endsWith("/chat/completions")
                ? base
                : base + "/chat/completions";
    }

    private String trimTrailingSlash(String value) {
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private String cleanModelText(String value) {
        String result = value == null ? "" : value.trim();
        if (result.startsWith("```json")) {
            result = result.substring(7);
        }
        else if (result.startsWith("```markdown")) {
            result = result.substring(11);
        }
        else if (result.startsWith("```")) {
            result = result.substring(3);
        }
        if (result.endsWith("```")) {
            result = result.substring(0, result.length() - 3);
        }
        return result.trim();
    }
}
