package com.careercompanion.rag.nana.application;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiStreamCancelledException;
import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.rag.nana.tool.NanaToolResult;
import com.careercompanion.rag.nana.tool.NanaToolService;
import com.careercompanion.rag.nana.tool.NanaToolScope;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@Profile("identity")
public class NanaPlannerService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(NanaPlannerService.class);
    private static final String PLAN_TOOL = "submit_agent_plan";
    private static final int PLAN_MAX_TOKENS = 1200;
    private static final String PLAN_SCHEMA = """
            {
              "type":"object",
              "additionalProperties":false,
              "required":["goal","constraints","steps"],
              "properties":{
                "goal":{"type":"string","minLength":1,"maxLength":500},
                "constraints":{
                  "type":"array","maxItems":12,
                  "items":{
                    "type":"object","additionalProperties":false,
                    "required":["name","value","source"],
                    "properties":{
                      "name":{"type":"string","minLength":1,"maxLength":80},
                      "value":{"type":"string","minLength":1,"maxLength":200},
                      "source":{"type":"string","minLength":1,"maxLength":80}
                    }
                  }
                },
                "steps":{
                  "type":"array","minItems":1,"maxItems":8,
                  "items":{
                    "type":"object","additionalProperties":false,
                    "required":[
                      "stepKey","title","action","successCriteria"
                    ],
                    "properties":{
                      "stepKey":{
                        "type":"string","minLength":1,"maxLength":64
                      },
                      "title":{
                        "type":"string","minLength":1,"maxLength":200
                      },
                      "action":{
                        "type":"string",
                        "enum":["TOOL","CLARIFY","RESPOND"]
                      },
                      "toolName":{
                        "type":"string","minLength":1,"maxLength":100
                      },
                      "successCriteria":{
                        "type":"string","minLength":1,"maxLength":500
                      }
                    }
                  }
                }
              }
            }
            """;
    private static final String PLANNER_PROMPT = """
            你是 NaNa Agent 的结构化 Planner。必须调用 submit_agent_plan，
            不能直接回答用户。

            从整个当前会话提取本轮真实目标和已经确认的约束，不能补造事实：
            - 用户说过“不限、都行、无需”表示对应限制被取消，必须保留；
            - 用户明确给出的技能、城市、方向等不能再次询问；
            - 学历、经验、薪资等可选字段不得被当成执行前置条件；
            - 能从已授权画像或工具获得的信息，优先计划调用能力，不机械追问；
            - 步骤必须少而明确，每步包含可验证的成功条件；
            - TOOL 步骤的 toolName 只能来自下方可用能力；
            - 最后必须有 RESPOND 或确实不可继续时的 CLARIFY。

            可用能力：
            %s
            """;

    private final AiConfigService aiConfigService;
    private final NanaToolService toolService;
    private final ObjectMapper objectMapper;

    public NanaPlannerService(
            AiConfigService aiConfigService,
            NanaToolService toolService,
            ObjectMapper objectMapper
    ) {
        this.aiConfigService = aiConfigService;
        this.toolService = toolService;
        this.objectMapper = objectMapper;
    }

    public NanaAgentPlan createPlan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaIntentFrame intent,
            AiStreamCancellation cancellation
    ) {
        return createPlan(
                config,
                principal,
                history,
                intent,
                null,
                cancellation
        );
    }

    public NanaAgentPlan createPlan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaIntentFrame intent,
            NanaToolScope scope,
            AiStreamCancellation cancellation
    ) {
        return requestPlan(
                config,
                principal,
                history,
                intent,
                null,
                scope,
                cancellation
        );
    }

    public NanaAgentPlan createPlan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            AiStreamCancellation cancellation
    ) {
        return createPlan(config, principal, history, null, cancellation);
    }

    public NanaAgentPlan replan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaAgentPlan previous,
            NanaToolResult failure,
            NanaIntentFrame intent,
            AiStreamCancellation cancellation
    ) {
        return replan(
                config,
                principal,
                history,
                previous,
                failure,
                intent,
                null,
                cancellation
        );
    }

    public NanaAgentPlan replan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaAgentPlan previous,
            NanaToolResult failure,
            NanaIntentFrame intent,
            NanaToolScope scope,
            AiStreamCancellation cancellation
    ) {
        String recovery = """
                上一版计划执行失败。必须保留仍然有效的用户约束，并根据失败事实
                生成修订计划；不要原样重复相同失败调用。
                上一版计划：
                %s
                失败工具：%s
                错误码：%s
                失败摘要：%s
                """.formatted(
                json(previous),
                failure.toolName(),
                failure.errorCode(),
                failure.summary()
        );
        return requestPlan(
                config,
                principal,
                history,
                intent,
                recovery,
                scope,
                cancellation
        );
    }

    public NanaAgentPlan replan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaAgentPlan previous,
            NanaToolResult failure,
            AiStreamCancellation cancellation
    ) {
        return replan(
                config,
                principal,
                history,
                previous,
                failure,
                null,
                cancellation
        );
    }

    private NanaAgentPlan requestPlan(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaIntentFrame intent,
            String recovery,
            NanaToolScope scope,
            AiStreamCancellation cancellation
    ) {
        cancellation.throwIfCancelled();
        List<AiToolDefinition> available =
                scope == null
                        ? toolService.definitions(principal)
                        : toolService.definitions(principal, scope);
        Set<String> allowedTools = available.stream()
                .map(AiToolDefinition::name)
                .collect(java.util.stream.Collectors.toCollection(
                        LinkedHashSet::new
                ));
        List<AiChatMessage> messages = new ArrayList<>();
        messages.add(new AiChatMessage(
                "system",
                PLANNER_PROMPT.formatted(catalog(available))
        ));
        if (scope != null) {
            messages.add(new AiChatMessage(
                    "system",
                    scope.contextSummary()
            ));
        }
        if (intent != null) {
            messages.add(new AiChatMessage(
                    "system",
                    intent.contextSummary()
            ));
        }
        if (recovery != null) {
            messages.add(new AiChatMessage("system", recovery));
        }
        messages.addAll(history);
        try {
            AiToolSelection selection = aiConfigService.selectTool(
                    config,
                    messages,
                    List.of(new AiToolDefinition(
                            PLAN_TOOL,
                            "提交当前请求的结构化执行计划",
                            PLAN_SCHEMA
                    )),
                    null,
                    PLAN_MAX_TOKENS,
                    cancellation
            );
            if (!PLAN_TOOL.equals(selection.toolName())) {
                NanaAgentPlan contentPlan = parseAssistantContent(
                        selection.assistantContent(),
                        allowedTools
                );
                if (contentPlan != null) {
                    return authoritative(
                            contentPlan,
                            intent,
                            allowedTools
                    );
                }
                LOGGER.info(
                        "Agent planner did not return required tool; "
                                + "using safe fallback"
                );
                return fallback(history, available, intent)
                        .asFallback("PLAN_TOOL_MISSING");
            }
            return authoritative(
                    parse(selection.argumentsJson(), allowedTools),
                    intent,
                    allowedTools
            );
        }
        catch (AiStreamCancelledException exception) {
            throw exception;
        }
        catch (RuntimeException exception) {
            LOGGER.warn(
                    "Agent planner failed; using safe fallback",
                    exception
            );
            return fallback(history, available, intent)
                    .asFallback("PLANNER_ERROR");
        }
    }

    private NanaAgentPlan authoritative(
            NanaAgentPlan proposed,
            NanaIntentFrame intent,
            Set<String> allowedTools
    ) {
        if (intent == null) {
            return proposed;
        }
        List<NanaAgentPlan.Step> steps =
                new ArrayList<>(proposed.steps());
        if (intent.intent() == NanaIntentFrame.Intent.GENERAL_CHAT) {
            steps.removeIf(step ->
                    step.action() == NanaAgentPlan.Action.TOOL
            );
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.JOB_SEARCH) {
            ensureToolStep(
                    steps,
                    allowedTools,
                    "job_search",
                    "查询真实在招职位",
                    "按结构化意图状态返回平台真实职位"
            );
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.RESUME_DIAGNOSIS) {
            ensureToolStep(
                    steps,
                    allowedTools,
                    "resume_diagnosis",
                    "诊断已保存简历",
                    "生成基于真实简历的诊断结果"
            );
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.KNOWLEDGE_QUERY) {
            ensureToolStep(
                    steps,
                    allowedTools,
                    "knowledge_search",
                    "检索知识库并重排证据",
                    "返回带文档名、原文链接和引用编号的知识库答案"
            );
        }
        else if (intent.intent()
                == NanaIntentFrame.Intent.MCP_ACTION) {
            allowedTools.stream()
                    .filter(name -> name.startsWith("mcp_"))
                    .findFirst()
                    .ifPresent(name -> ensureToolStep(
                            steps,
                            allowedTools,
                            name,
                            "调用 MCP 实时能力",
                            "获得通过 JSON-RPC MCP 返回的真实结果"
                    ));
        }
        if (intent.ambiguous()) {
            steps.removeIf(step ->
                    step.action() != NanaAgentPlan.Action.CLARIFY
            );
            if (steps.stream().noneMatch(step ->
                    step.action() == NanaAgentPlan.Action.CLARIFY)) {
                steps.add(new NanaAgentPlan.Step(
                        uniqueKey("clarify", steps),
                        "澄清会改变执行路径的真实歧义",
                        NanaAgentPlan.Action.CLARIFY,
                        null,
                        "只询问一个必要问题"
                ));
            }
        }
        NanaAgentPlan accepted = new NanaAgentPlan(
                intent.normalizedGoal(),
                intent.planConstraints(),
                steps,
                proposed.plannerSource(),
                proposed.plannerFallbackReason()
        );
        return proposed.plannerSource()
                == NanaAgentPlan.PlannerSource.FALLBACK
                || accepted.steps().equals(proposed.steps())
                ? accepted
                : accepted.asPolicyRepaired();
    }

    private void ensureToolStep(
            List<NanaAgentPlan.Step> steps,
            Set<String> allowedTools,
            String toolName,
            String title,
            String successCriteria
    ) {
        if (!allowedTools.contains(toolName)
                || steps.stream().anyMatch(step ->
                toolName.equals(step.toolName()))) {
            return;
        }
        int terminalIndex = -1;
        for (int index = 0; index < steps.size(); index++) {
            if (steps.get(index).action()
                    != NanaAgentPlan.Action.TOOL) {
                terminalIndex = index;
                break;
            }
        }
        NanaAgentPlan.Step required = new NanaAgentPlan.Step(
                uniqueKey(toolName, steps),
                title,
                NanaAgentPlan.Action.TOOL,
                toolName,
                successCriteria
        );
        if (terminalIndex < 0) {
            steps.add(required);
        }
        else {
            steps.add(terminalIndex, required);
        }
    }

    private NanaAgentPlan parseAssistantContent(
            String content,
            Set<String> allowedTools
    ) {
        if (content == null || content.isBlank()) {
            return null;
        }
        String candidate = content.trim();
        int objectStart = candidate.indexOf('{');
        int objectEnd = candidate.lastIndexOf('}');
        if (objectStart < 0 || objectEnd <= objectStart) {
            return null;
        }
        try {
            return parse(
                    candidate.substring(objectStart, objectEnd + 1),
                    allowedTools
            );
        }
        catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private NanaAgentPlan parse(
            String raw,
            Set<String> allowedTools
    ) {
        try {
            JsonNode root = objectMapper.readTree(raw);
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("plan");
            }
            String goal = boundedText(root.get("goal"), 500);
            List<NanaAgentPlan.Constraint> constraints =
                    parseConstraints(root.path("constraints"));
            ParsedSteps parsed =
                    parseSteps(root.path("steps"), allowedTools);
            List<NanaAgentPlan.Step> steps = parsed.steps();
            if (steps.isEmpty()) {
                throw new IllegalArgumentException("steps");
            }
            boolean hasTerminal = steps.stream().anyMatch(step ->
                    step.action() == NanaAgentPlan.Action.RESPOND
                            || step.action()
                            == NanaAgentPlan.Action.CLARIFY
            );
            if (!hasTerminal) {
                steps.add(new NanaAgentPlan.Step(
                        uniqueKey("respond", steps),
                        "基于已确认事实回答用户",
                        NanaAgentPlan.Action.RESPOND,
                        null,
                        "回答完成且不补造工具未返回的事实"
                ));
            }
            NanaAgentPlan plan = new NanaAgentPlan(
                    goal,
                    constraints,
                    steps
            );
            return parsed.repaired() || !hasTerminal
                    ? plan.asPolicyRepaired()
                    : plan;
        }
        catch (JsonProcessingException | IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid agent plan", exception);
        }
    }

    private List<NanaAgentPlan.Constraint> parseConstraints(
            JsonNode node
    ) {
        if (!node.isArray()) {
            return List.of();
        }
        List<NanaAgentPlan.Constraint> result = new ArrayList<>();
        for (JsonNode item : node) {
            if (result.size() >= 12 || !item.isObject()) {
                break;
            }
            String name = boundedText(item.get("name"), 80);
            String value = boundedText(item.get("value"), 200);
            String source = boundedText(item.get("source"), 80);
            result.add(new NanaAgentPlan.Constraint(
                    name,
                    value,
                    source
            ));
        }
        return result;
    }

    private ParsedSteps parseSteps(
            JsonNode node,
            Set<String> allowedTools
    ) {
        if (!node.isArray()) {
            return new ParsedSteps(new ArrayList<>(), true);
        }
        List<NanaAgentPlan.Step> result = new ArrayList<>();
        Set<String> keys = new LinkedHashSet<>();
        boolean repaired = false;
        for (JsonNode item : node) {
            if (result.size() >= 8) {
                repaired = true;
                break;
            }
            if (!item.isObject()) {
                repaired = true;
                break;
            }
            NanaAgentPlan.Action action = NanaAgentPlan.Action.valueOf(
                    boundedText(item.get("action"), 24)
                            .toUpperCase(Locale.ROOT)
            );
            String toolName = optionalText(item.get("toolName"), 100);
            if (action == NanaAgentPlan.Action.TOOL
                    && (toolName == null
                    || !allowedTools.contains(toolName))) {
                repaired = true;
                continue;
            }
            String baseKey = boundedText(item.get("stepKey"), 64)
                    .replaceAll("[^\\p{L}\\p{N}_-]", "_");
            String key = baseKey;
            int suffix = 2;
            while (!keys.add(key)) {
                repaired = true;
                key = baseKey + "_" + suffix++;
            }
            result.add(new NanaAgentPlan.Step(
                    key,
                    boundedText(item.get("title"), 200),
                    action,
                    action == NanaAgentPlan.Action.TOOL
                            ? toolName
                            : null,
                    boundedText(item.get("successCriteria"), 500)
            ));
        }
        return new ParsedSteps(result, repaired);
    }

    private record ParsedSteps(
            List<NanaAgentPlan.Step> steps,
            boolean repaired
    ) {
    }

    private NanaAgentPlan fallback(
            List<AiChatMessage> history,
            List<AiToolDefinition> available,
            NanaIntentFrame intent
    ) {
        if (intent != null) {
            return fallbackFromIntent(intent, available);
        }
        String goal = history.stream()
                .filter(message -> "user".equals(message.role()))
                .map(AiChatMessage::content)
                .filter(content -> content != null && !content.isBlank())
                .reduce((first, second) -> second)
                .orElse("完成当前用户请求");
        if (goal.length() > 500) {
            goal = goal.substring(0, 500);
        }
        String conversationContext = history.stream()
                .filter(message -> "user".equals(message.role()))
                .map(AiChatMessage::content)
                .filter(content ->
                        content != null && !content.isBlank()
                )
                .collect(java.util.stream.Collectors.joining("\n"));
        String normalized = conversationContext.toLowerCase(
                Locale.ROOT
        );
        String normalizedGoal = goal.toLowerCase(Locale.ROOT);
        List<NanaAgentPlan.Constraint> constraints =
                new ArrayList<>();
        String explicitCity = List.of(
                        "北京",
                        "上海",
                        "广州",
                        "深圳",
                        "杭州",
                        "成都",
                        "南京",
                        "武汉",
                        "西安"
                ).stream()
                .filter(normalizedGoal::contains)
                .findFirst()
                .orElse(null);
        if (explicitCity != null) {
            constraints.add(new NanaAgentPlan.Constraint(
                    "城市",
                    explicitCity,
                    "用户当前消息"
            ));
        }
        else if (normalizedGoal.contains("所有城市")
                || normalizedGoal.contains("城市不限")
                || normalizedGoal.contains("全国")) {
            constraints.add(new NanaAgentPlan.Constraint(
                    "城市",
                    "不限",
                    "用户当前消息"
            ));
        }
        List<String> skills = new ArrayList<>();
        for (String skill : List.of(
                "Java",
                "Python",
                "Go",
                "C++",
                "Redis",
                "MySQL"
        )) {
            if (normalized.contains(
                    skill.toLowerCase(Locale.ROOT)
            )) {
                skills.add(skill);
            }
        }
        if (!skills.isEmpty()) {
            constraints.add(new NanaAgentPlan.Constraint(
                    "技能",
                    String.join("、", skills),
                    "用户当前消息"
            ));
        }

        List<NanaAgentPlan.Step> steps = new ArrayList<>();
        if (containsAny(
                normalized,
                "岗位",
                "职位",
                "找工作",
                "推荐工作"
        )) {
            addFallbackToolStep(
                    steps,
                    available,
                    "job_search",
                    "职位",
                    "查询真实在招职位",
                    "返回平台当前可见的真实职位"
            );
        }
        else if (containsAny(
                normalized,
                "诊断简历",
                "简历诊断",
                "分析简历"
        )) {
            addFallbackToolStep(
                    steps,
                    available,
                    "resume_diagnosis",
                    "诊断",
                    "诊断已保存简历",
                    "生成基于真实简历的诊断结果"
            );
        }
        steps.add(new NanaAgentPlan.Step(
                uniqueKey("respond", steps),
                "汇总已确认事实并回答用户",
                NanaAgentPlan.Action.RESPOND,
                null,
                "回答完成且不补造工具未返回的事实"
        ));
        return new NanaAgentPlan(
                goal,
                constraints,
                steps
        );
    }

    private NanaAgentPlan fallbackFromIntent(
            NanaIntentFrame intent,
            List<AiToolDefinition> available
    ) {
        List<NanaAgentPlan.Step> steps = new ArrayList<>();
        if (!intent.ambiguous()
                && intent.intent() == NanaIntentFrame.Intent.JOB_SEARCH) {
            addFallbackToolStep(
                    steps,
                    available,
                    "job_search",
                    "职位",
                    "查询真实在招职位",
                    "按结构化意图状态返回平台真实职位"
            );
        }
        else if (!intent.ambiguous() && intent.intent()
                == NanaIntentFrame.Intent.RESUME_DIAGNOSIS) {
            addFallbackToolStep(
                    steps,
                    available,
                    "resume_diagnosis",
                    "诊断",
                    "诊断已保存简历",
                    "生成基于真实简历的诊断结果"
            );
        }
        else if (!intent.ambiguous() && intent.intent()
                == NanaIntentFrame.Intent.KNOWLEDGE_QUERY) {
            addFallbackToolStep(
                    steps,
                    available,
                    "knowledge_search",
                    "知识库",
                    "检索知识库并重排证据",
                    "返回带文档名、原文链接和引用编号的答案"
            );
        }
        else if (!intent.ambiguous() && intent.intent()
                == NanaIntentFrame.Intent.MCP_ACTION) {
            addFallbackToolStep(
                    steps,
                    available,
                    "__dynamic_mcp__",
                    "[MCP]",
                    "调用 MCP 实时能力",
                    "获得通过 JSON-RPC MCP 返回的真实结果"
            );
        }
        NanaAgentPlan.Action terminal = intent.ambiguous()
                ? NanaAgentPlan.Action.CLARIFY
                : NanaAgentPlan.Action.RESPOND;
        steps.add(new NanaAgentPlan.Step(
                uniqueKey(
                        terminal == NanaAgentPlan.Action.CLARIFY
                                ? "clarify"
                                : "respond",
                        steps
                ),
                terminal == NanaAgentPlan.Action.CLARIFY
                        ? "澄清真实歧义"
                        : "汇总已确认事实并回答用户",
                terminal,
                null,
                terminal == NanaAgentPlan.Action.CLARIFY
                        ? "只询问一个会改变执行路径的必要问题"
                        : "回答完成且不补造工具未返回的事实"
        ));
        return new NanaAgentPlan(
                intent.normalizedGoal(),
                intent.planConstraints(),
                steps
        );
    }

    private void addFallbackToolStep(
            List<NanaAgentPlan.Step> steps,
            List<AiToolDefinition> available,
            String preferredName,
            String descriptionCue,
            String title,
            String successCriteria
    ) {
        String toolName = available.stream()
                .filter(definition ->
                        preferredName.equals(definition.name())
                )
                .map(AiToolDefinition::name)
                .findFirst()
                .orElseGet(() -> available.stream()
                        .filter(definition ->
                                definition.description() != null
                                        && definition.description()
                                        .contains(descriptionCue)
                        )
                        .map(AiToolDefinition::name)
                        .findFirst()
                        .orElse(null)
                );
        if (toolName == null) {
            return;
        }
        steps.add(new NanaAgentPlan.Step(
                uniqueKey(preferredName, steps),
                title,
                NanaAgentPlan.Action.TOOL,
                toolName,
                successCriteria
        ));
    }

    private boolean containsAny(
            String value,
            String... candidates
    ) {
        for (String candidate : candidates) {
            if (value.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    private String catalog(List<AiToolDefinition> definitions) {
        if (definitions.isEmpty()) {
            return "- 当前没有可调用工具，只能计划 RESPOND 或 CLARIFY";
        }
        return definitions.stream()
                .map(definition -> "- " + definition.name()
                        + "：" + definition.description())
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    private String boundedText(JsonNode node, int max) {
        String value = optionalText(node, max);
        if (value == null) {
            throw new IllegalArgumentException("text");
        }
        return value;
    }

    private String optionalText(JsonNode node, int max) {
        if (node == null || !node.isTextual()
                || node.asText().isBlank()) {
            return null;
        }
        String value = node.asText().trim();
        return value.length() <= max
                ? value
                : value.substring(0, max);
    }

    private String uniqueKey(
            String base,
            List<NanaAgentPlan.Step> steps
    ) {
        Set<String> keys = steps.stream()
                .map(NanaAgentPlan.Step::stepKey)
                .collect(java.util.stream.Collectors.toSet());
        String result = base;
        int suffix = 2;
        while (keys.contains(result)) {
            result = base + "_" + suffix++;
        }
        return result;
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        }
        catch (JsonProcessingException exception) {
            return "{}";
        }
    }
}
