package com.careercompanion.rag.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Component
@Profile("identity")
public class McpHttpClient {

    public static final String PROTOCOL_VERSION = "2025-11-25";
    private static final int MAX_PAGES = 20;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final URI endpoint;
    private final String bearerToken;
    private final Duration discoveryTtl;
    private final AtomicLong requestIds = new AtomicLong();
    private volatile McpCatalogSnapshot cached;

    @Autowired
    public McpHttpClient(
            ObjectMapper objectMapper,
            @Value("${career-companion.mcp.client.endpoint:http://127.0.0.1:8080/mcp}")
            String endpoint,
            @Value("${career-companion.mcp.client-token:}")
            String bearerToken,
            @Value("${career-companion.mcp.discovery-ttl-seconds:60}")
            long discoveryTtlSeconds
    ) {
        this(
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build(),
                endpoint,
                bearerToken,
                Duration.ofSeconds(
                        Math.max(5L, Math.min(discoveryTtlSeconds, 3600L))
                )
        );
    }

    McpHttpClient(
            ObjectMapper objectMapper,
            HttpClient httpClient,
            String endpoint,
            String bearerToken,
            Duration discoveryTtl
    ) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.endpoint = validateEndpoint(endpoint);
        this.bearerToken = bearerToken == null ? "" : bearerToken.trim();
        this.discoveryTtl = discoveryTtl;
    }

    public McpCatalogSnapshot catalog() {
        McpCatalogSnapshot current = cached;
        if (current != null
                && current.discoveredAt().plus(discoveryTtl)
                .isAfter(Instant.now())) {
            return current;
        }
        return refresh();
    }

    public synchronized McpCatalogSnapshot refresh() {
        JsonNode initialized = request(
                "initialize",
                objectMapper.valueToTree(Map.of(
                        "protocolVersion", PROTOCOL_VERSION,
                        "capabilities", Map.of(),
                        "clientInfo", Map.of(
                                "name", "career-companion-agent",
                                "version", "1.0.0"
                        )
                )),
                false
        );
        String negotiated = initialized.path("protocolVersion").asText();
        if (!PROTOCOL_VERSION.equals(negotiated)
                && !"2025-06-18".equals(negotiated)) {
            throw new McpProtocolException(
                    "MCP server selected an unsupported protocol version",
                    false
            );
        }
        notification("notifications/initialized", objectMapper.createObjectNode());
        JsonNode serverInfo = initialized.path("serverInfo");
        List<McpCatalogSnapshot.Tool> tools = listTools();
        List<McpCatalogSnapshot.Resource> resources = listResources();
        List<McpCatalogSnapshot.Prompt> prompts = listPrompts();
        McpCatalogSnapshot discovered = new McpCatalogSnapshot(
                "career",
                negotiated,
                serverInfo.path("name").asText("unknown"),
                serverInfo.path("version").asText("unknown"),
                initialized.path("instructions").asText(""),
                initialized.path("capabilities").deepCopy(),
                tools,
                resources,
                prompts,
                Instant.now()
        );
        cached = discovered;
        return discovered;
    }

    public ToolCallResult callTool(
            String name,
            JsonNode arguments
    ) {
        ObjectNode params = objectMapper.createObjectNode();
        params.put("name", name);
        params.set(
                "arguments",
                arguments == null
                        ? objectMapper.createObjectNode()
                        : arguments
        );
        JsonNode result = request("tools/call", params, true);
        return new ToolCallResult(
                result.path("isError").asBoolean(false),
                result.path("content").deepCopy(),
                result.path("structuredContent").deepCopy()
        );
    }

    public JsonNode readResource(String uri) {
        return request(
                "resources/read",
                objectMapper.valueToTree(Map.of("uri", uri)),
                true
        );
    }

    public JsonNode getPrompt(String name, Map<String, String> arguments) {
        return request(
                "prompts/get",
                objectMapper.valueToTree(Map.of(
                        "name", name,
                        "arguments", arguments == null
                                ? Map.of()
                                : arguments
                )),
                true
        );
    }

    private List<McpCatalogSnapshot.Tool> listTools() {
        List<McpCatalogSnapshot.Tool> result = new ArrayList<>();
        for (JsonNode item : listAll("tools/list", "tools")) {
            JsonNode schema = item.path("inputSchema");
            if (!item.path("name").isTextual() || !schema.isObject()) {
                continue;
            }
            result.add(new McpCatalogSnapshot.Tool(
                    item.path("name").asText(),
                    text(item, "title"),
                    item.path("description").asText(""),
                    schema.deepCopy(),
                    item.path("annotations").deepCopy()
            ));
        }
        return List.copyOf(result);
    }

    private List<McpCatalogSnapshot.Resource> listResources() {
        List<McpCatalogSnapshot.Resource> result = new ArrayList<>();
        for (JsonNode item : listAll("resources/list", "resources")) {
            if (!item.path("uri").isTextual()) {
                continue;
            }
            result.add(new McpCatalogSnapshot.Resource(
                    item.path("uri").asText(),
                    item.path("name").asText(""),
                    text(item, "title"),
                    item.path("description").asText(""),
                    text(item, "mimeType")
            ));
        }
        return List.copyOf(result);
    }

    private List<McpCatalogSnapshot.Prompt> listPrompts() {
        List<McpCatalogSnapshot.Prompt> result = new ArrayList<>();
        for (JsonNode item : listAll("prompts/list", "prompts")) {
            if (!item.path("name").isTextual()) {
                continue;
            }
            result.add(new McpCatalogSnapshot.Prompt(
                    item.path("name").asText(),
                    text(item, "title"),
                    item.path("description").asText(""),
                    item.path("arguments").deepCopy()
            ));
        }
        return List.copyOf(result);
    }

    private List<JsonNode> listAll(String method, String field) {
        List<JsonNode> result = new ArrayList<>();
        String cursor = null;
        for (int page = 0; page < MAX_PAGES; page++) {
            ObjectNode params = objectMapper.createObjectNode();
            if (cursor != null) {
                params.put("cursor", cursor);
            }
            JsonNode response = request(method, params, true);
            JsonNode items = response.path(field);
            if (!items.isArray()) {
                throw new McpProtocolException(
                        "MCP " + method + " returned no " + field,
                        false
                );
            }
            items.forEach(result::add);
            String next = text(response, "nextCursor");
            if (next == null || next.isBlank()) {
                return List.copyOf(result);
            }
            if (next.equals(cursor)) {
                throw new McpProtocolException(
                        "MCP pagination cursor did not advance",
                        false
                );
            }
            cursor = next;
        }
        throw new McpProtocolException(
                "MCP pagination exceeded safety limit",
                false
        );
    }

    private JsonNode request(
            String method,
            JsonNode params,
            boolean initialized
    ) {
        long id = requestIds.incrementAndGet();
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("jsonrpc", "2.0");
        payload.put("id", id);
        payload.put("method", method);
        payload.set(
                "params",
                params == null ? objectMapper.createObjectNode() : params
        );
        JsonNode response = send(method, params, payload, initialized, false);
        if (!response.path("jsonrpc").asText("").equals("2.0")
                || response.path("id").asLong(Long.MIN_VALUE) != id) {
            throw new McpProtocolException(
                    "MCP server returned a mismatched JSON-RPC response",
                    false
            );
        }
        if (response.has("error")) {
            int code = response.at("/error/code").asInt();
            throw new McpProtocolException(
                    "MCP JSON-RPC error " + code + ": "
                            + response.at("/error/message").asText(),
                    code == -32603 || code <= -32000
            );
        }
        JsonNode result = response.get("result");
        if (result == null) {
            throw new McpProtocolException(
                    "MCP response has no result",
                    false
            );
        }
        return result;
    }

    private void notification(String method, JsonNode params) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("jsonrpc", "2.0");
        payload.put("method", method);
        payload.set("params", params);
        send(method, params, payload, true, true);
    }

    private JsonNode send(
            String method,
            JsonNode params,
            ObjectNode payload,
            boolean initialized,
            boolean notification
    ) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(endpoint)
                    .timeout(REQUEST_TIMEOUT)
                    .header(
                            "Accept",
                            "application/json, text/event-stream"
                    )
                    .header("Content-Type", "application/json")
                    .header("Mcp-Method", method)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(payload),
                            StandardCharsets.UTF_8
                    ));
            if (initialized) {
                builder.header(
                        "MCP-Protocol-Version",
                        PROTOCOL_VERSION
                );
            }
            String name = requestName(params);
            if (name != null) {
                builder.header("Mcp-Name", name);
            }
            if (!bearerToken.isBlank()) {
                builder.header(
                        "Authorization",
                        "Bearer " + bearerToken
                );
            }
            HttpResponse<String> response = httpClient.send(
                    builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            if (notification && (response.statusCode() == 202
                    || response.statusCode() == 204)) {
                return objectMapper.createObjectNode();
            }
            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {
                throw new McpProtocolException(
                        "MCP server returned HTTP " + response.statusCode(),
                        response.statusCode() == 429
                                || response.statusCode() >= 500
                );
            }
            String contentType = response.headers()
                    .firstValue("Content-Type")
                    .orElse("");
            return contentType.contains("text/event-stream")
                    ? parseSse(response.body())
                    : objectMapper.readTree(response.body());
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new McpProtocolException(
                    "MCP request was interrupted",
                    true,
                    exception
            );
        }
        catch (McpProtocolException exception) {
            throw exception;
        }
        catch (Exception exception) {
            throw new McpProtocolException(
                    "MCP server is unavailable",
                    true,
                    exception
            );
        }
    }

    private JsonNode parseSse(String body) throws JsonProcessingException {
        for (String line : body.split("\\R")) {
            if (!line.startsWith("data:")) {
                continue;
            }
            String data = line.substring(5).trim();
            if (!data.isBlank()) {
                JsonNode parsed = objectMapper.readTree(data);
                if (parsed.has("id")) {
                    return parsed;
                }
            }
        }
        throw new McpProtocolException(
                "MCP SSE response contained no JSON-RPC result",
                false
        );
    }

    private String requestName(JsonNode params) {
        if (params == null) {
            return null;
        }
        String name = text(params, "name");
        if (name != null) {
            return name;
        }
        return text(params, "uri");
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isTextual()
                ? value.asText()
                : null;
    }

    private URI validateEndpoint(String value) {
        try {
            URI uri = URI.create(value.trim());
            if (uri.getHost() == null
                    || uri.getFragment() != null
                    || (!"https".equalsIgnoreCase(uri.getScheme())
                    && !"http".equalsIgnoreCase(uri.getScheme()))) {
                throw new IllegalArgumentException("endpoint");
            }
            boolean loopback = "127.0.0.1".equals(uri.getHost())
                    || "localhost".equalsIgnoreCase(uri.getHost())
                    || "::1".equals(uri.getHost());
            if ("http".equalsIgnoreCase(uri.getScheme()) && !loopback) {
                throw new IllegalArgumentException(
                        "Remote MCP endpoints must use HTTPS"
                );
            }
            return uri;
        }
        catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "Invalid MCP endpoint configuration",
                    exception
            );
        }
    }

    public record ToolCallResult(
            boolean error,
            JsonNode content,
            JsonNode structuredContent
    ) {
    }
}
