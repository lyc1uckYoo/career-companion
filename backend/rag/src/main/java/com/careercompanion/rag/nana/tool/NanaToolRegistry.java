package com.careercompanion.rag.nana.tool;

import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.rag.mcp.McpNanaToolCatalog;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Component
@Profile("identity")
public class NanaToolRegistry {

    private final Map<String, RegisteredTool> localTools;
    private final Map<String, RegisteredTool> dynamicCache =
            new ConcurrentHashMap<>();
    private final NanaToolSchemaValidator schemaValidator;
    private final McpNanaToolCatalog mcpCatalog;

    @Autowired
    public NanaToolRegistry(
            List<NanaTool> tools,
            ObjectMapper objectMapper,
            McpNanaToolCatalog mcpCatalog
    ) {
        this.schemaValidator =
                new NanaToolSchemaValidator(objectMapper);
        this.mcpCatalog = mcpCatalog;
        Map<String, RegisteredTool> registered =
                new LinkedHashMap<>();
        for (NanaTool tool : tools) {
            JsonNode schema = schemaValidator.parseSchema(
                    tool.name(),
                    tool.inputSchema()
            );
            RegisteredTool entry = new RegisteredTool(tool, schema);
            if (registered.putIfAbsent(tool.name(), entry) != null) {
                throw new IllegalStateException(
                        "Duplicate NaNa tool: " + tool.name()
                );
            }
        }
        this.localTools = Collections.unmodifiableMap(registered);
    }

    public NanaToolRegistry(
            List<NanaTool> tools,
            ObjectMapper objectMapper
    ) {
        this.schemaValidator =
                new NanaToolSchemaValidator(objectMapper);
        this.mcpCatalog = null;
        Map<String, RegisteredTool> registered = new LinkedHashMap<>();
        for (NanaTool tool : tools) {
            JsonNode schema = schemaValidator.parseSchema(
                    tool.name(),
                    tool.inputSchema()
            );
            if (registered.putIfAbsent(
                    tool.name(),
                    new RegisteredTool(tool, schema)
            ) != null) {
                throw new IllegalStateException(
                        "Duplicate NaNa tool: " + tool.name()
                );
            }
        }
        this.localTools = Collections.unmodifiableMap(registered);
    }

    public boolean contains(String toolName) {
        return localTools.containsKey(toolName)
                || dynamicCache.containsKey(toolName);
    }

    public List<AiToolDefinition> definitions(
            AuthenticatedPrincipal principal
    ) {
        return definitions(principal, null);
    }

    public List<AiToolDefinition> definitions(
            AuthenticatedPrincipal principal,
            NanaToolScope scope
    ) {
        return registeredTools(principal).values().stream()
                .map(RegisteredTool::tool)
                .filter(tool -> tool.availableTo(principal))
                .filter(tool -> scope == null || scope.allows(tool.name()))
                .map(tool -> new AiToolDefinition(
                        tool.name(),
                        "[%s] %s".formatted(
                                tool.transport().name(),
                                tool.plannerInstruction()
                        ),
                        tool.inputSchema()
                ))
                .toList();
    }

    public List<ToolCatalogEntry> catalog(
            AuthenticatedPrincipal principal
    ) {
        return registeredTools(principal).values().stream()
                .map(RegisteredTool::tool)
                .filter(tool -> tool.availableTo(principal))
                .map(tool -> new ToolCatalogEntry(
                        tool.name(),
                        tool.transport(),
                        tool.plannerInstruction(),
                        tool.executionPolicy() == null
                                ? NanaToolExecutionPolicy.Access.READ_ONLY
                                : tool.executionPolicy().access()
                ))
                .toList();
    }

    public boolean availableTo(
            String toolName,
            AuthenticatedPrincipal principal
    ) {
        return availableTo(toolName, principal, null);
    }

    public boolean availableTo(
            String toolName,
            AuthenticatedPrincipal principal,
            NanaToolScope scope
    ) {
        RegisteredTool registered = registeredTools(principal).get(toolName);
        NanaTool tool = registered == null
                ? null
                : registered.tool();
        return tool != null
                && tool.availableTo(principal)
                && (scope == null || scope.allows(toolName));
    }

    public String callSummary(NanaToolCall call) {
        NanaTool tool = tool(call.toolName());
        return tool == null
                ? "正在检查可用工具"
                : tool.callSummary();
    }

    public String resultAnalysis(NanaToolResult result) {
        NanaTool tool = tool(result.toolName());
        if (tool == null) {
            return result.summary();
        }
        try {
            return tool.resultAnalysis(result);
        }
        catch (RuntimeException exception) {
            return result.summary();
        }
    }

    public String modelInstruction(String toolName) {
        NanaTool tool = tool(toolName);
        if (tool == null) {
            return "只基于本轮受控工具结果回答，不得补造工具没有返回的事实。";
        }
        String instruction = tool.modelInstruction();
        return instruction == null || instruction.isBlank()
                ? "只基于本轮受控工具结果回答，不得补造工具没有返回的事实。"
                : instruction;
    }

    public String directAnswer(List<NanaToolResult> results) {
        if (results == null || results.size() != 1) {
            return null;
        }
        NanaToolResult result = results.get(0);
        if (!"SUCCESS".equals(result.status())) {
            return null;
        }
        NanaTool tool = tool(result.toolName());
        if (tool == null) {
            return null;
        }
        try {
            String answer = tool.directAnswer(result);
            return answer == null || answer.isBlank()
                    ? null
                    : answer.trim();
        }
        catch (RuntimeException ignored) {
            // Fall through to the normal model synthesis.
            return null;
        }
    }

    public List<NanaToolSuggestion> suggestions(
            AuthenticatedPrincipal principal,
            List<NanaToolResult> results
    ) {
        List<NanaToolSuggestion> candidates =
                new java.util.ArrayList<>();
        for (NanaToolResult result : results) {
            NanaTool tool = tool(result.toolName());
            if (tool == null) {
                continue;
            }
            try {
                List<NanaToolSuggestion> toolSuggestions =
                        tool.suggestions(principal, result);
                if (toolSuggestions != null) {
                    candidates.addAll(toolSuggestions);
                }
            }
            catch (RuntimeException ignored) {
                // A recommendation must never break a completed answer.
            }
        }
        if (candidates.isEmpty()) {
            for (RegisteredTool registered :
                    registeredTools(principal).values()) {
                NanaTool tool = registered.tool();
                try {
                    List<NanaToolSuggestion> opening =
                            tool.openingSuggestions(principal);
                    if (opening != null) {
                        candidates.addAll(opening);
                    }
                }
                catch (RuntimeException ignored) {
                    // One tool must not hide other registered capabilities.
                }
            }
        }
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        return candidates.stream()
                .filter(item -> seen.add(item.id()))
                .limit(3)
                .toList();
    }

    public NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call
    ) {
        return execute(principal, call, null);
    }

    public NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call,
            NanaToolScope scope
    ) {
        RegisteredTool registered =
                registeredTools(principal).get(call.toolName());
        NanaTool tool = registered == null
                ? null
                : registered.tool();
        if (tool == null || !tool.availableTo(principal)
                || (scope != null && !scope.allows(call.toolName()))) {
            return NanaToolResult.error(
                    call.toolName(),
                    "NaNa 未获准使用这个工具",
                    call.traceNodeId(),
                    "NANA_TOOL_NOT_ALLOWED"
            );
        }
        NanaToolSchemaValidator.Validation validation =
                schemaValidator.validate(
                        registered.schema(),
                        call.argumentsJson()
                );
        if (!validation.valid()) {
            return NanaToolResult.error(
                    call.toolName(),
                    "工具参数未通过 Schema 校验："
                            + validation.error(),
                    call.traceNodeId(),
                    "NANA_TOOL_ARGUMENTS_INVALID"
            );
        }
        NanaToolExecutionPolicy policy = tool.executionPolicy();
        if (policy == null) {
            policy = NanaToolExecutionPolicy.readOnly();
        }
        int attempts = policy.access()
                == NanaToolExecutionPolicy.Access.READ_ONLY
                ? policy.maxAttempts()
                : 1;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return tool.execute(principal, call)
                        .withAttempts(attempt);
            }
            catch (RuntimeException exception) {
                if (attempt == attempts
                        || !policy.canRetry(exception)) {
                    return NanaToolResult.error(
                            call.toolName(),
                            "工具执行暂时没有完成，请稍后重试",
                            call.traceNodeId(),
                            "NANA_TOOL_EXECUTION_FAILED"
                    ).withAttempts(attempt);
                }
            }
        }
        throw new IllegalStateException("Unreachable tool execution");
    }

    private NanaTool tool(String toolName) {
        RegisteredTool registered = localTools.get(toolName);
        if (registered == null) {
            registered = dynamicCache.get(toolName);
        }
        return registered == null ? null : registered.tool();
    }

    private Map<String, RegisteredTool> registeredTools(
            AuthenticatedPrincipal principal
    ) {
        Map<String, RegisteredTool> result =
                new LinkedHashMap<>(localTools);
        if (mcpCatalog == null) {
            return result;
        }
        List<NanaTool> dynamic;
        try {
            dynamic = mcpCatalog.tools(principal);
        }
        catch (RuntimeException exception) {
            dynamic = List.of();
        }
        for (NanaTool tool : dynamic) {
            if (result.containsKey(tool.name())) {
                continue;
            }
            try {
                RegisteredTool registered = new RegisteredTool(
                        tool,
                        schemaValidator.parseSchema(
                                tool.name(),
                                tool.inputSchema()
                        )
                );
                result.put(tool.name(), registered);
                dynamicCache.put(tool.name(), registered);
            }
            catch (RuntimeException ignored) {
                // One invalid remote schema must not hide safe local tools.
            }
        }
        return result;
    }

    public record ToolCatalogEntry(
            String name,
            NanaToolTransport transport,
            String description,
            NanaToolExecutionPolicy.Access access
    ) {
    }

    private record RegisteredTool(
            NanaTool tool,
            JsonNode schema
    ) {
    }
}
