package com.careercompanion.rag.nana.tool;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.rag.nana.application.NanaIntentFrame;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Profile("identity")
public class NanaToolService {

    private static final String TOOL_SELECTION_PROMPT = """
            你是 NaNa Agent 的工具决策节点。可调用能力只来自本次请求通过原生
            tools 字段提供的函数定义，不得假设或发明其他工具。
            如果某个函数明确适合用户意图且调用条件充分，直接调用该函数。
            彼此不依赖结果的多个能力应在同一轮返回多个 tool_calls 并行执行；
            有依赖关系时只调用当前可执行的一个，等待结果后再决定。
            如果函数说明要求的关键条件不足，只返回一个简短自然的中文澄清问题，
            不要调用函数；每次只问最关键的一项，并且必须严格输出：
            CLARIFY: <一个简短的澄清问题>
            如果不需要任何函数即可正常回答，只返回：NO_TOOL
            不要回答用户的业务问题，不要输出工具清单、JSON 或实现细节。
            """;
    private static final String SCOPE_TOOL = "submit_tool_scope";
    private static final String SCOPE_PROMPT = """
            你是 Agent 的动态工具搜索器，不回答用户问题。根据完整对话和候选能力目录，
            选择本轮可能实际需要的最小工具集合，并调用 submit_tool_scope。
            规则：
            - 只选择目录中存在的工具，最多 8 个；
            - 普通问答不需要工具时返回空数组；
            - 查询知识库/文档/手册/规范时选择 SKILL 工具；
            - 查询平台真实岗位时选择岗位工具；需要画像辅助时同时选择画像工具；
            - 用户明确要求 MCP 或需要 MCP 实时数据时选择对应 MCP 工具；
            - MUTATING 工具不得进入自动 Scope；
            - 不要因为“可能有用”而加载无关工具。

            候选目录：
            %s
            """;

    private final AiConfigService aiConfigService;
    private final ObjectMapper objectMapper;
    private final NanaToolRegistry registry;
    private final NanaToolArgumentPolicy argumentPolicy;
    private final NanaSkillCatalog skillCatalog;

    @Autowired
    public NanaToolService(
            AiConfigService aiConfigService,
            ObjectMapper objectMapper,
            NanaToolRegistry registry,
            NanaToolArgumentPolicy argumentPolicy,
            NanaSkillCatalog skillCatalog
    ) {
        this.aiConfigService = aiConfigService;
        this.objectMapper = objectMapper;
        this.registry = registry;
        this.argumentPolicy = argumentPolicy;
        this.skillCatalog = skillCatalog;
    }

    public NanaToolService(
            AiConfigService aiConfigService,
            ObjectMapper objectMapper,
            NanaToolRegistry registry
    ) {
        this(
                aiConfigService,
                objectMapper,
                registry,
                new NanaToolArgumentPolicy(objectMapper),
                new NanaSkillCatalog()
        );
    }

    public NanaToolService(
            AiConfigService aiConfigService,
            ObjectMapper objectMapper,
            NanaToolRegistry registry,
            NanaToolArgumentPolicy argumentPolicy
    ) {
        this(
                aiConfigService,
                objectMapper,
                registry,
                argumentPolicy,
                new NanaSkillCatalog()
        );
    }

    public NanaToolScope openScope(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            AiStreamCancellation cancellation
    ) {
        List<NanaToolRegistry.ToolCatalogEntry> catalog =
                registry.catalog(principal).stream()
                        .filter(entry -> entry.access()
                                == NanaToolExecutionPolicy.Access.READ_ONLY)
                        .toList();
        if (catalog.isEmpty()) {
            return scope(Set.of(), "当前没有可用的只读工具");
        }
        Set<String> selected;
        String reason;
        try {
            ObjectNode schema = scopeSchema(catalog);
            List<AiChatMessage> messages = new java.util.ArrayList<>();
            messages.add(new AiChatMessage(
                    "system",
                    SCOPE_PROMPT.formatted(catalogText(catalog))
            ));
            int from = Math.max(0, history.size() - 12);
            messages.addAll(history.subList(from, history.size()));
            AiToolSelection selection = aiConfigService.selectTool(
                    config,
                    messages,
                    List.of(new AiToolDefinition(
                            SCOPE_TOOL,
                            "提交本轮最小动态工具范围",
                            objectMapper.writeValueAsString(schema)
                    )),
                    SCOPE_TOOL,
                    700,
                    cancellation
            );
            JsonNode arguments = objectMapper.readTree(
                    selection.argumentsJson()
            );
            selected = selectedTools(
                    arguments.path("toolNames"),
                    catalog
            );
            reason = arguments.path("reason").asText(
                    "模型根据当前对话选择"
            );
        }
        catch (Exception exception) {
            selected = fallbackScope(history, catalog);
            reason = "动态工具搜索降级为受控目录匹配";
        }
        return scope(selected, reason);
    }

    public NanaToolScope reconcileScope(
            AuthenticatedPrincipal principal,
            NanaToolScope discovered,
            NanaIntentFrame intent
    ) {
        if (discovered == null || intent == null) {
            return discovered;
        }
        Set<String> available = registry.catalog(principal).stream()
                .filter(entry -> entry.access()
                        == NanaToolExecutionPolicy.Access.READ_ONLY)
                .map(NanaToolRegistry.ToolCatalogEntry::name)
                .collect(java.util.stream.Collectors.toSet());
        LinkedHashSet<String> selected = new LinkedHashSet<>(
                discovered.allowedToolNames()
        );
        if (intent.intent() == NanaIntentFrame.Intent.JOB_SEARCH) {
            if (containsAny(
                    intent.normalizedGoal().toLowerCase(Locale.ROOT),
                    "知识库",
                    "文档",
                    "手册",
                    "规范"
            )) {
                addAvailable(selected, available, "knowledge_search");
            }
            addAvailable(selected, available, "job_search");
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.RESUME_DIAGNOSIS) {
            addAvailable(selected, available, "resume_diagnosis");
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.KNOWLEDGE_QUERY) {
            addAvailable(selected, available, "knowledge_search");
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.MCP_ACTION) {
            available.stream()
                    .filter(name -> name.startsWith("mcp_"))
                    .findFirst()
                    .ifPresent(selected::add);
        }
        if (selected.equals(discovered.allowedToolNames())) {
            return discovered;
        }
        return scope(
                selected,
                discovered.reason()
                        + "；基于已确认意图补齐必需只读工具"
        );
    }

    private void addAvailable(
            Set<String> selected,
            Set<String> available,
            String toolName
    ) {
        if (available.contains(toolName)) {
            selected.add(toolName);
        }
    }

    private NanaToolScope scope(Set<String> selected, String reason) {
        List<NanaSkillCatalog.Skill> skills =
                skillCatalog.loadForTools(selected);
        return new NanaToolScope(
                UUID.randomUUID().toString(),
                selected,
                skills.stream().map(NanaSkillCatalog.Skill::id).toList(),
                skills.stream()
                        .map(NanaSkillCatalog.Skill::instructions)
                        .toList(),
                reason
        );
    }

    private ObjectNode scopeSchema(
            List<NanaToolRegistry.ToolCatalogEntry> catalog
    ) {
        ObjectNode schema = objectMapper.createObjectNode();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        ArrayNode required = schema.putArray("required");
        required.add("toolNames");
        required.add("reason");
        ObjectNode properties = schema.putObject("properties");
        ObjectNode names = properties.putObject("toolNames");
        names.put("type", "array");
        names.put("maxItems", 8);
        ObjectNode items = names.putObject("items");
        items.put("type", "string");
        ArrayNode values = items.putArray("enum");
        catalog.forEach(entry -> values.add(entry.name()));
        ObjectNode reason = properties.putObject("reason");
        reason.put("type", "string");
        reason.put("minLength", 1);
        reason.put("maxLength", 300);
        return schema;
    }

    private Set<String> selectedTools(
            JsonNode names,
            List<NanaToolRegistry.ToolCatalogEntry> catalog
    ) {
        Set<String> allowed = catalog.stream()
                .map(NanaToolRegistry.ToolCatalogEntry::name)
                .collect(java.util.stream.Collectors.toSet());
        LinkedHashSet<String> selected = new LinkedHashSet<>();
        if (names.isArray()) {
            for (JsonNode name : names) {
                if (selected.size() >= 8) {
                    break;
                }
                if (name.isTextual()
                        && allowed.contains(name.asText())) {
                    selected.add(name.asText());
                }
            }
        }
        return selected;
    }

    private Set<String> fallbackScope(
            List<AiChatMessage> history,
            List<NanaToolRegistry.ToolCatalogEntry> catalog
    ) {
        String query = history.stream()
                .filter(message -> "user".equals(message.role()))
                .map(AiChatMessage::content)
                .filter(value -> value != null)
                .reduce((left, right) -> right)
                .orElse("")
                .toLowerCase(Locale.ROOT);
        LinkedHashSet<String> selected = new LinkedHashSet<>();
        for (NanaToolRegistry.ToolCatalogEntry entry : catalog) {
            String description = (entry.name() + " " + entry.description())
                    .toLowerCase(Locale.ROOT);
            boolean match = query.contains("mcp")
                    && entry.transport() == NanaToolTransport.MCP;
            match |= containsAny(query, "知识库", "文档", "手册", "规范")
                    && entry.transport() == NanaToolTransport.SKILL;
            match |= containsAny(query, "岗位", "职位", "找工作", "招聘")
                    && (entry.name().contains("job")
                    || entry.name().contains("profile"));
            match |= query.contains("简历")
                    && entry.name().contains("resume");
            if (!match) {
                for (String token : query.split("[\\s,，。！？?；;]+")) {
                    if (token.length() >= 3
                            && description.contains(token)) {
                        match = true;
                        break;
                    }
                }
            }
            if (match && selected.size() < 8) {
                selected.add(entry.name());
            }
        }
        return selected;
    }

    private boolean containsAny(String value, String... candidates) {
        for (String candidate : candidates) {
            if (value.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    private String catalogText(
            List<NanaToolRegistry.ToolCatalogEntry> catalog
    ) {
        return catalog.stream()
                .map(entry -> "- %s [%s/%s]：%s".formatted(
                        entry.name(),
                        entry.transport(),
                        entry.access(),
                        entry.description()
                ))
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    public NanaToolPlan plan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaIntentFrame intent,
            AiStreamCancellation cancellation
    ) {
        return plan(
                config,
                principal,
                history,
                intent,
                null,
                cancellation
        );
    }

    public NanaToolPlan plan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaIntentFrame intent,
            NanaToolScope scope,
            AiStreamCancellation cancellation
    ) {
        cancellation.throwIfCancelled();
        List<AiToolDefinition> definitions =
                registry.definitions(principal, scope);
        if (definitions.isEmpty()) {
            return NanaToolPlan.chat();
        }
        List<AiChatMessage> decisionMessages =
                new java.util.ArrayList<>();
        decisionMessages.add(new AiChatMessage(
                "system",
                TOOL_SELECTION_PROMPT
        ));
        if (scope != null) {
            decisionMessages.add(new AiChatMessage(
                    "system",
                    scope.contextSummary()
            ));
        }
        if (intent != null) {
            decisionMessages.add(new AiChatMessage(
                    "system",
                    intent.contextSummary()
            ));
        }
        decisionMessages.addAll(history);
        AiToolSelection selection = aiConfigService.selectTool(
                config,
                decisionMessages,
                definitions,
                cancellation
        );
        if (selection.callsTool()) {
            if (!registry.availableTo(
                    selection.toolName(),
                    principal,
                    scope
            )) {
                return NanaToolPlan.chat();
            }
            String toolCallId = selection.toolCallId() == null
                    || selection.toolCallId().isBlank()
                    ? "call_" + UUID.randomUUID()
                    : selection.toolCallId();
            NanaToolCall call = argumentPolicy.reconcile(
                    new NanaToolCall(
                            toolCallId,
                            selection.toolName(),
                            selection.argumentsJson(),
                            UUID.randomUUID().toString()
                    ),
                    intent
            );
            return new NanaToolPlan(
                    NanaToolPlan.Decision.TOOL,
                    registry.callSummary(call),
                    null,
                    call
            );
        }
        String content = selection.assistantContent() == null
                ? ""
                : selection.assistantContent().trim();
        if (content.startsWith("CLARIFY:")
                && !hasSuccessfulToolResult(history)) {
            String question = content.substring(
                    "CLARIFY:".length()
            ).trim();
            if (question.isBlank()) {
                return NanaToolPlan.chat();
            }
            return new NanaToolPlan(
                    NanaToolPlan.Decision.CLARIFY,
                    "还需要补充一个关键条件，才能安全使用已注册能力",
                    question,
                    null
            );
        }
        return NanaToolPlan.chat();
    }

    public List<NanaToolPlan> planMany(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaIntentFrame intent,
            NanaToolScope scope,
            AiStreamCancellation cancellation
    ) {
        cancellation.throwIfCancelled();
        List<AiToolDefinition> definitions =
                registry.definitions(principal, scope);
        if (intent != null
                && intent.ambiguous()
                && !hasSuccessfulToolResult(history)) {
            return List.of(new NanaToolPlan(
                    NanaToolPlan.Decision.CLARIFY,
                    "当前缺少会改变职位查询结果的必要方向",
                    "你想找什么岗位方向，或者希望使用哪些技能？",
                    null
            ));
        }
        if (definitions.isEmpty()) {
            return List.of(NanaToolPlan.chat());
        }
        List<AiChatMessage> decisionMessages =
                new java.util.ArrayList<>();
        decisionMessages.add(new AiChatMessage(
                "system",
                TOOL_SELECTION_PROMPT
        ));
        if (scope != null) {
            decisionMessages.add(new AiChatMessage(
                    "system",
                    scope.contextSummary()
            ));
        }
        if (intent != null) {
            decisionMessages.add(new AiChatMessage(
                    "system",
                    intent.contextSummary()
            ));
        }
        decisionMessages.addAll(history);
        List<AiToolSelection> selections = aiConfigService.selectTools(
                config,
                decisionMessages,
                definitions,
                cancellation
        );
        List<NanaToolPlan> plans = new java.util.ArrayList<>();
        Set<String> signatures = new LinkedHashSet<>();
        for (AiToolSelection selection : selections) {
            if (plans.size() >= 3 || !selection.callsTool()
                    || !registry.availableTo(
                    selection.toolName(),
                    principal,
                    scope
            )) {
                continue;
            }
            String signature = selection.toolName()
                    + "\n" + selection.argumentsJson();
            if (!signatures.add(signature)) {
                continue;
            }
            String toolCallId = selection.toolCallId() == null
                    || selection.toolCallId().isBlank()
                    ? "call_" + UUID.randomUUID()
                    : selection.toolCallId();
            NanaToolCall call = argumentPolicy.reconcile(
                    new NanaToolCall(
                            toolCallId,
                            selection.toolName(),
                            selection.argumentsJson(),
                            UUID.randomUUID().toString()
                    ),
                    intent
            );
            plans.add(new NanaToolPlan(
                    NanaToolPlan.Decision.TOOL,
                    registry.callSummary(call),
                    null,
                    call
            ));
        }
        if (!plans.isEmpty()) {
            return List.copyOf(plans);
        }
        List<NanaToolPlan> required = requiredIntentPlans(
                definitions,
                intent,
                history
        );
        if (!required.isEmpty()) {
            return required;
        }
        AiToolSelection selection = selections.isEmpty()
                ? null
                : selections.get(0);
        String content = selection == null
                || selection.assistantContent() == null
                ? ""
                : selection.assistantContent().trim();
        if (content.startsWith("CLARIFY:")
                && !hasSuccessfulToolResult(history)) {
            String question = content.substring(
                    "CLARIFY:".length()
            ).trim();
            if (!question.isBlank()) {
                return List.of(new NanaToolPlan(
                        NanaToolPlan.Decision.CLARIFY,
                        "还需要补充一个关键条件，才能安全使用已注册能力",
                        question,
                        null
                ));
            }
        }
        return List.of(NanaToolPlan.chat());
    }

    private List<NanaToolPlan> requiredIntentPlans(
            List<AiToolDefinition> definitions,
            NanaIntentFrame intent,
            List<AiChatMessage> history
    ) {
        if (intent == null || hasSuccessfulToolResult(history)) {
            return List.of();
        }
        LinkedHashSet<String> required = new LinkedHashSet<>();
        String goal = intent.normalizedGoal().toLowerCase(Locale.ROOT);
        if (intent.intent() == NanaIntentFrame.Intent.JOB_SEARCH) {
            if (containsAny(goal, "知识库", "文档", "手册", "规范")) {
                required.add("knowledge_search");
            }
            required.add("job_search");
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.RESUME_DIAGNOSIS) {
            required.add("resume_diagnosis");
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.KNOWLEDGE_QUERY) {
            required.add("knowledge_search");
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.MCP_ACTION) {
            definitions.stream()
                    .map(AiToolDefinition::name)
                    .filter(name -> name.startsWith("mcp_"))
                    .findFirst()
                    .ifPresent(required::add);
        }
        Set<String> available = definitions.stream()
                .map(AiToolDefinition::name)
                .collect(java.util.stream.Collectors.toSet());
        List<NanaToolPlan> result = new java.util.ArrayList<>();
        for (String toolName : required) {
            if (!available.contains(toolName)) {
                continue;
            }
            NanaToolCall call = argumentPolicy.reconcile(
                    new NanaToolCall(
                            "call_" + UUID.randomUUID(),
                            toolName,
                            fallbackArguments(toolName, intent),
                            UUID.randomUUID().toString()
                    ).withDecisionSource(
                            NanaToolCall.DecisionSource.POLICY_REQUIRED
                    ),
                    intent
            );
            result.add(new NanaToolPlan(
                    NanaToolPlan.Decision.TOOL,
                    registry.callSummary(call),
                    null,
                    call
            ));
        }
        return List.copyOf(result);
    }

    private String fallbackArguments(
            String toolName,
            NanaIntentFrame intent
    ) {
        ObjectNode arguments = objectMapper.createObjectNode();
        if ("knowledge_search".equals(toolName)) {
            arguments.put("query", intent.normalizedGoal());
        }
        else if ("job_search".equals(toolName)) {
            java.util.regex.Matcher size = java.util.regex.Pattern.compile(
                    "(?i)size\\s*(?:设成|设置为|=|为)?\\s*(\\d+)"
            ).matcher(intent.normalizedGoal());
            if (size.find()) {
                arguments.put("size", Integer.parseInt(size.group(1)));
            }
        }
        else if (toolName.startsWith("mcp_")) {
            NanaIntentFrame.Slot city = intent.slot("city");
            if (city != null && !city.values().isEmpty()) {
                arguments.put("city", city.values().get(0));
            }
        }
        try {
            return objectMapper.writeValueAsString(arguments);
        }
        catch (JsonProcessingException exception) {
            return "{}";
        }
    }

    public NanaToolPlan plan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            AiStreamCancellation cancellation
    ) {
        return plan(config, principal, history, null, cancellation);
    }

    private boolean hasSuccessfulToolResult(
            List<AiChatMessage> history
    ) {
        return history.stream()
                .filter(message -> "tool".equals(message.role()))
                .map(AiChatMessage::content)
                .filter(content -> content != null)
                .anyMatch(content ->
                        content.contains("\"status\":\"SUCCESS\"")
                );
    }

    public List<AiToolDefinition> definitions(
            AuthenticatedPrincipal principal
    ) {
        return registry.definitions(principal);
    }

    public List<AiToolDefinition> definitions(
            AuthenticatedPrincipal principal,
            NanaToolScope scope
    ) {
        return registry.definitions(principal, scope);
    }

    public String callSummary(NanaToolCall call) {
        return registry.callSummary(call);
    }

    public NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call
    ) {
        return registry.execute(principal, call);
    }

    public NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call,
            NanaToolScope scope
    ) {
        return registry.execute(principal, call, scope);
    }

    public String resultAnalysis(NanaToolResult result) {
        return registry.resultAnalysis(result);
    }

    public List<NanaToolSuggestion> suggestions(
            AuthenticatedPrincipal principal,
            List<NanaToolResult> results
    ) {
        return registry.suggestions(principal, results);
    }

    public String directAnswer(List<NanaToolResult> results) {
        return registry.directAnswer(results);
    }

    public AiChatMessage selectionContext(
            NanaToolCall call
    ) {
        return AiChatMessage.assistantToolCall(
                call.toolCallId(),
                call.toolName(),
                call.argumentsJson(),
                null
        );
    }

    public AiChatMessage modelContext(
            NanaToolCall call,
            NanaToolResult result
    ) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(Map.of(
                    "toolName",
                    result.toolName(),
                    "status",
                    result.status(),
                    "summary",
                    result.summary(),
                    "data",
                    result.data() == null
                            ? Map.of()
                            : result.data(),
                    "errorCode",
                    result.errorCode() == null
                            ? ""
                            : result.errorCode(),
                    "instruction",
                    registry.modelInstruction(result.toolName())
            ));
        }
        catch (JsonProcessingException exception) {
            payload = """
                    {"toolName":"%s","status":"ERROR",\
                    "summary":"工具结果无法读取"}\
                    """.formatted(result.toolName());
        }
        return AiChatMessage.toolResult(
                call.toolCallId(),
                call.toolName(),
                payload
        );
    }

    public AiChatMessage clarificationContext(NanaToolPlan plan) {
        return new AiChatMessage(
                "system",
                """
                本轮 Agent 判断调用已注册能力所需的信息不足，尚未执行任何工具。
                请只提出一个简短、自然的澄清问题，不得声称已经读取或查询外部数据。
                建议问题：%s
                """.formatted(plan.clarificationQuestion() == null
                        ? "为了继续处理，你愿意补充一下最关键的目标或条件吗？"
                        : plan.clarificationQuestion())
        );
    }

}
