package com.careercompanion.mcp;

import com.careercompanion.framework.auth.PublicEndpoint;
import com.careercompanion.recruitment.job.publicview.application.PublicJobPageView;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQuery;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQueryService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RestController
@Profile("identity")
@PublicEndpoint
@RequestMapping("/mcp")
public class CareerMcpProtocolController {

    static final String PROTOCOL_VERSION = "2025-11-25";
    private static final Set<String> SUPPORTED_VERSIONS = Set.of(
            PROTOCOL_VERSION,
            "2025-06-18"
    );
    private static final String SERVER_NAME = "career-companion-mcp";
    private static final String MARKET_TOOL = "career_job_market_snapshot";
    private static final String MARKET_RESOURCE =
            "career://job-market/usage-guide";
    private static final String MARKET_PROMPT = "career_market_analysis";

    private final ObjectMapper objectMapper;
    private final PublicJobQueryService jobQueryService;
    private final String bearerToken;
    private final boolean allowUnauthenticatedLoopback;

    public CareerMcpProtocolController(
            ObjectMapper objectMapper,
            PublicJobQueryService jobQueryService,
            @Value("${career-companion.mcp.server-token:}")
            String bearerToken,
            @Value("${career-companion.mcp.allow-unauthenticated-loopback:false}")
            boolean allowUnauthenticatedLoopback
    ) {
        this.objectMapper = objectMapper;
        this.jobQueryService = jobQueryService;
        this.bearerToken = bearerToken == null ? "" : bearerToken.trim();
        this.allowUnauthenticatedLoopback = allowUnauthenticatedLoopback;
    }

    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<JsonNode> post(
            @RequestBody JsonNode request,
            @RequestHeader(
                    name = "MCP-Protocol-Version",
                    required = false
            ) String protocolHeader,
            @RequestHeader(
                    name = HttpHeaders.AUTHORIZATION,
                    required = false
            ) String authorization,
            @RequestHeader(
                    name = HttpHeaders.ORIGIN,
                    required = false
            ) String origin,
            HttpServletRequest servletRequest
    ) {
        if (!authorized(authorization, servletRequest)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(error(null, -32001, "Unauthorized"));
        }
        if (!allowedOrigin(origin)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(error(null, -32002, "Origin is not allowed"));
        }
        if (request == null
                || !"2.0".equals(request.path("jsonrpc").asText())
                || !request.path("method").isTextual()) {
            return ResponseEntity.badRequest()
                    .body(error(id(request), -32600, "Invalid Request"));
        }
        String method = request.path("method").asText();
        if (!"initialize".equals(method)
                && (protocolHeader == null
                || !SUPPORTED_VERSIONS.contains(protocolHeader))) {
            return ResponseEntity.badRequest().body(
                    error(id(request), -32602, "Unsupported protocol version")
            );
        }
        JsonNode requestId = id(request);
        if (requestId == null) {
            return notification(method)
                    ? ResponseEntity.accepted().build()
                    : ResponseEntity.badRequest().body(
                            error(null, -32600, "Request id is required")
                    );
        }
        try {
            JsonNode result = dispatch(
                    method,
                    request.path("params")
            );
            if (result == null) {
                return ResponseEntity.ok(
                        error(requestId, -32601, "Method not found")
                );
            }
            return ResponseEntity.ok(success(requestId, result));
        }
        catch (IllegalArgumentException exception) {
            return ResponseEntity.ok(
                    error(requestId, -32602, "Invalid params")
            );
        }
        catch (RuntimeException exception) {
            return ResponseEntity.ok(
                    error(requestId, -32603, "Internal error")
            );
        }
    }

    private JsonNode dispatch(String method, JsonNode params) {
        return switch (method) {
            case "initialize" -> initialize(params);
            case "ping" -> objectMapper.createObjectNode();
            case "tools/list" -> toolsList();
            case "tools/call" -> toolsCall(params);
            case "resources/list" -> resourcesList();
            case "resources/read" -> resourcesRead(params);
            case "prompts/list" -> promptsList();
            case "prompts/get" -> promptsGet(params);
            default -> null;
        };
    }

    private JsonNode initialize(JsonNode params) {
        String requested = params.path("protocolVersion").asText("");
        if (!SUPPORTED_VERSIONS.contains(requested)) {
            throw new IllegalArgumentException("protocolVersion");
        }
        ObjectNode capabilities = objectMapper.createObjectNode();
        capabilities.set(
                "tools",
                objectMapper.valueToTree(Map.of("listChanged", false))
        );
        capabilities.set(
                "resources",
                objectMapper.valueToTree(Map.of(
                        "subscribe", false,
                        "listChanged", false
                ))
        );
        capabilities.set(
                "prompts",
                objectMapper.valueToTree(Map.of("listChanged", false))
        );
        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", requested);
        result.set("capabilities", capabilities);
        result.set("serverInfo", objectMapper.valueToTree(Map.of(
                "name", SERVER_NAME,
                "title", "研途伴侣职业数据 MCP",
                "version", "1.0.0"
        )));
        result.put(
                "instructions",
                "只提供平台公开职位事实；工具结果不包含用户私人数据。"
        );
        return result;
    }

    private JsonNode toolsList() {
        ObjectNode schema = objectMapper.createObjectNode();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        ObjectNode properties = schema.putObject("properties");
        properties.set("city", objectMapper.valueToTree(Map.of(
                "type", "string",
                "maxLength", 50,
                "description", "可选城市"
        )));
        properties.set("skills", objectMapper.valueToTree(Map.of(
                "type", "array",
                "maxItems", 10,
                "items", Map.of("type", "string", "maxLength", 50),
                "description", "可选技能"
        )));
        properties.set("limit", objectMapper.valueToTree(Map.of(
                "type", "integer",
                "minimum", 1,
                "maximum", 10,
                "description", "返回样例职位数量"
        )));
        ObjectNode tool = objectMapper.createObjectNode();
        tool.put("name", MARKET_TOOL);
        tool.put("title", "公开职位市场快照");
        tool.put(
                "description",
                "按城市和技能查询平台当前真实可见职位总量与样例职位"
        );
        tool.set("inputSchema", schema);
        tool.set("annotations", objectMapper.valueToTree(Map.of(
                "readOnlyHint", true,
                "destructiveHint", false,
                "idempotentHint", true,
                "openWorldHint", false
        )));
        ObjectNode result = objectMapper.createObjectNode();
        result.set("tools", objectMapper.createArrayNode().add(tool));
        return result;
    }

    private JsonNode toolsCall(JsonNode params) {
        if (!MARKET_TOOL.equals(params.path("name").asText())) {
            throw new IllegalArgumentException("name");
        }
        JsonNode arguments = params.path("arguments");
        String city = optionalText(arguments, "city", 50);
        List<String> skills = strings(arguments.path("skills"), 10, 50);
        int limit = arguments.path("limit").isMissingNode()
                ? 5
                : arguments.path("limit").asInt();
        if (limit < 1 || limit > 10) {
            throw new IllegalArgumentException("limit");
        }
        PublicJobPageView page = jobQueryService.list(PublicJobQuery.parse(
                "1",
                Integer.toString(limit),
                null,
                city == null ? null : List.of(city),
                skills,
                null,
                null,
                null,
                null,
                null,
                null,
                "NEWEST"
        ));
        ObjectNode structured = objectMapper.createObjectNode();
        structured.put("total", page.total());
        structured.set("items", objectMapper.valueToTree(page.items()));
        if (city != null) {
            structured.put("city", city);
        }
        structured.set("skills", objectMapper.valueToTree(skills));
        ObjectNode result = objectMapper.createObjectNode();
        result.set("structuredContent", structured);
        result.set(
                "content",
                objectMapper.createArrayNode().add(
                        objectMapper.valueToTree(Map.of(
                                "type", "text",
                                "text", "当前匹配到 " + page.total()
                                        + " 个真实可见职位，返回 "
                                        + page.items().size() + " 个样例。"
                        ))
                )
        );
        result.put("isError", false);
        return result;
    }

    private JsonNode resourcesList() {
        ObjectNode resource = objectMapper.createObjectNode();
        resource.put("uri", MARKET_RESOURCE);
        resource.put("name", "job-market-usage-guide");
        resource.put("title", "职位市场数据使用说明");
        resource.put(
                "description",
                "说明公开职位市场快照的数据边界和可见性规则"
        );
        resource.put("mimeType", "text/markdown");
        ObjectNode result = objectMapper.createObjectNode();
        result.set(
                "resources",
                objectMapper.createArrayNode().add(resource)
        );
        return result;
    }

    private JsonNode resourcesRead(JsonNode params) {
        if (!MARKET_RESOURCE.equals(params.path("uri").asText())) {
            throw new IllegalArgumentException("uri");
        }
        ObjectNode content = objectMapper.createObjectNode();
        content.put("uri", MARKET_RESOURCE);
        content.put("mimeType", "text/markdown");
        content.put(
                "text",
                """
                # 职位市场数据边界
                - 只统计已发布、未到期、企业审核通过且企业账号有效的职位。
                - city 和 skills 是可选过滤条件。
                - 返回的是调用时的实时平台事实，不代表录用承诺。
                """
        );
        ObjectNode result = objectMapper.createObjectNode();
        result.set(
                "contents",
                objectMapper.createArrayNode().add(content)
        );
        return result;
    }

    private JsonNode promptsList() {
        ObjectNode prompt = objectMapper.createObjectNode();
        prompt.put("name", MARKET_PROMPT);
        prompt.put("title", "职位市场分析");
        prompt.put(
                "description",
                "生成严格基于 MCP 市场快照的分析提示"
        );
        ArrayNode arguments = prompt.putArray("arguments");
        arguments.add(objectMapper.valueToTree(Map.of(
                "name", "city",
                "description", "需要分析的城市",
                "required", false
        )));
        ObjectNode result = objectMapper.createObjectNode();
        result.set("prompts", objectMapper.createArrayNode().add(prompt));
        return result;
    }

    private JsonNode promptsGet(JsonNode params) {
        if (!MARKET_PROMPT.equals(params.path("name").asText())) {
            throw new IllegalArgumentException("name");
        }
        String city = optionalText(
                params.path("arguments"),
                "city",
                50
        );
        String target = city == null ? "全国" : city;
        ObjectNode message = objectMapper.createObjectNode();
        message.put("role", "user");
        message.set("content", objectMapper.valueToTree(Map.of(
                "type", "text",
                "text", "请调用职位市场快照工具分析" + target
                        + "的真实职位数量、样例岗位和技能分布；"
                        + "所有结论必须引用工具结果。"
        )));
        ObjectNode result = objectMapper.createObjectNode();
        result.put("description", target + "职位市场分析提示");
        result.set(
                "messages",
                objectMapper.createArrayNode().add(message)
        );
        return result;
    }

    private ObjectNode success(JsonNode id, JsonNode result) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);
        response.set("result", result);
        return response;
    }

    private ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id == null) {
            response.putNull("id");
        }
        else {
            response.set("id", id);
        }
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message);
        return response;
    }

    private JsonNode id(JsonNode request) {
        if (request == null || !request.has("id")
                || request.get("id").isNull()) {
            return null;
        }
        return request.get("id");
    }

    private boolean notification(String method) {
        return "notifications/initialized".equals(method)
                || "notifications/cancelled".equals(method);
    }

    private boolean authorized(
            String authorization,
            HttpServletRequest request
    ) {
        if (!bearerToken.isBlank()) {
            return ("Bearer " + bearerToken).equals(authorization);
        }
        if (!allowUnauthenticatedLoopback) {
            return false;
        }
        String address = request.getRemoteAddr();
        return "127.0.0.1".equals(address)
                || "0:0:0:0:0:0:0:1".equals(address)
                || "::1".equals(address);
    }

    private boolean allowedOrigin(String origin) {
        if (origin == null || origin.isBlank()) {
            return true;
        }
        String normalized = origin.toLowerCase(Locale.ROOT);
        return normalized.startsWith("http://127.0.0.1:")
                || normalized.startsWith("http://localhost:")
                || normalized.startsWith("https://127.0.0.1:")
                || normalized.startsWith("https://localhost:");
    }

    private String optionalText(
            JsonNode node,
            String name,
            int maxCodePoints
    ) {
        JsonNode value = node.path(name);
        if (value.isMissingNode() || value.isNull()
                || value.asText().isBlank()) {
            return null;
        }
        if (!value.isTextual()) {
            throw new IllegalArgumentException(name);
        }
        String normalized = value.asText().trim();
        if (normalized.codePointCount(0, normalized.length())
                > maxCodePoints) {
            throw new IllegalArgumentException(name);
        }
        return normalized;
    }

    private List<String> strings(
            JsonNode node,
            int maxItems,
            int maxCodePoints
    ) {
        if (node.isMissingNode() || node.isNull()) {
            return List.of();
        }
        if (!node.isArray() || node.size() > maxItems) {
            throw new IllegalArgumentException("array");
        }
        java.util.LinkedHashSet<String> values =
                new java.util.LinkedHashSet<>();
        for (JsonNode item : node) {
            if (!item.isTextual()) {
                throw new IllegalArgumentException("array item");
            }
            String value = item.asText().trim();
            if (value.isBlank()
                    || value.codePointCount(0, value.length())
                    > maxCodePoints) {
                throw new IllegalArgumentException("array item");
            }
            values.add(value);
        }
        return List.copyOf(values);
    }
}
