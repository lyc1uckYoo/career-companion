package com.careercompanion.rag.nana.application;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiStreamCancelledException;
import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.rag.nana.tool.NanaToolService;
import com.careercompanion.rag.nana.tool.NanaToolScope;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Profile("identity")
public class NanaIntentUnderstandingService {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            NanaIntentUnderstandingService.class
    );
    private static final String SUBMIT_INTENT = "submit_dialogue_state";
    private static final int MAX_TOKENS = 1200;
    private static final Set<String> ALLOWED_SLOTS = Set.of(
            "city",
            "skills",
            "requiredSkills",
            "position",
            "company",
            "salaryMin",
            "salaryMax",
            "education",
            "employmentTypes",
            "experience"
    );
    private static final Set<String> SENSITIVE_FILTERS = Set.of(
            "city",
            "skills",
            "company",
            "salaryMin",
            "salaryMax",
            "education",
            "employmentTypes",
            "experience",
            "requiredSkills",
            "position"
    );
    private static final List<String> KNOWN_SKILLS = List.of(
            "Java",
            "Python",
            "Go",
            "C++",
            "C#",
            "JavaScript",
            "TypeScript",
            "Spring Boot",
            "Spring",
            "MySQL",
            "Redis",
            "Docker",
            "Vue",
            "React"
    );
    private static final List<String> KNOWN_CITIES = List.of(
            "北京",
            "上海",
            "广州",
            "深圳",
            "杭州",
            "成都",
            "南京",
            "武汉",
            "西安",
            "苏州",
            "重庆",
            "天津"
    );
    private static final String SCHEMA = """
            {
              "type":"object",
              "additionalProperties":false,
              "required":[
                "intent","confidence","ambiguous","normalizedGoal","slots"
              ],
              "properties":{
                "intent":{
                  "type":"string",
                  "enum":[
                    "JOB_SEARCH","RESUME_DIAGNOSIS","KNOWLEDGE_QUERY",
                    "MCP_ACTION","GENERAL_CHAT","UNKNOWN"
                  ]
                },
                "confidence":{"type":"number","minimum":0,"maximum":1},
                "ambiguous":{"type":"boolean"},
                "normalizedGoal":{"type":"string","minLength":1,"maxLength":500},
                "slots":{
                  "type":"array","maxItems":20,
                  "items":{
                    "type":"object","additionalProperties":false,
                    "required":[
                      "key","values","operation","source","strength","evidence"
                    ],
                    "properties":{
                      "key":{
                        "type":"string",
                        "enum":[
                          "city","skills","requiredSkills","position","company",
                          "salaryMin","salaryMax","education","employmentTypes",
                          "experience"
                        ]
                      },
                      "values":{
                        "type":"array","items":{"type":"string"},"maxItems":12
                      },
                      "operation":{
                        "type":"string","enum":["SET","CLEAR","KEEP"]
                      },
                      "source":{
                        "type":"string",
                        "enum":[
                          "USER_EXPLICIT","CONVERSATION","PROFILE","TOOL",
                          "MODEL_INFERENCE"
                        ]
                      },
                      "strength":{
                        "type":"string",
                        "enum":["HARD","PREFERENCE","CONTEXT"]
                      },
                      "evidence":{"type":"string","maxLength":300}
                    }
                  }
                }
              }
            }
            """;
    private static final String PROMPT = """
            你是 NaNa Agent 的对话理解层，不回答用户，也不执行工具。必须调用
            submit_dialogue_state，把本轮理解转换为结构化对话状态。

            这不是单标签关键词分类。结合完整对话解析指代、省略、修正和取消：
            - 当前用户明确表达优先于历史；“不限、都行、全国、无需、不考虑”
              对相应槽位输出 CLEAR；
            - “沿用刚才、还是之前的”输出历史有效值并标为 CONVERSATION；
            - 只有“只看、必须、至少、不超过”等明确限制才是 HARD；
              “优先、最好、倾向”是 PREFERENCE，其余推断是 CONTEXT；
            - 绝不能把简历中的学历、经历、城市、薪资或用工倾向当作用户筛选条件；
            - 不得增加用户没有说过的条件。evidence 必须是用户原话的短片段；
            - 只有两个不同能力都合理且无法安全选择时 ambiguous=true；
              可选筛选条件没说不算歧义，也不应追问。

            意图说明：
            JOB_SEARCH=查询、筛选、推荐真实职位；
            RESUME_DIAGNOSIS=分析或修改简历；
            KNOWLEDGE_QUERY=根据知识库、已入库文档、手册或规范检索并回答；
            MCP_ACTION=用户明确要求使用 MCP；
            GENERAL_CHAT=无需工具的正常问答；
            UNKNOWN=确实无法理解。

            当前运行时能力目录：
            %s
            """;

    private final AiConfigService aiConfigService;
    private final NanaToolService toolService;
    private final ObjectMapper objectMapper;

    public NanaIntentUnderstandingService(
            AiConfigService aiConfigService,
            NanaToolService toolService,
            ObjectMapper objectMapper
    ) {
        this.aiConfigService = aiConfigService;
        this.toolService = toolService;
        this.objectMapper = objectMapper;
    }

    public NanaIntentFrame understand(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            AiStreamCancellation cancellation
    ) {
        return understand(
                config,
                principal,
                history,
                null,
                cancellation
        );
    }

    public NanaIntentFrame understand(
            AiCallConfig config,
            AuthenticatedPrincipal principal,
            List<AiChatMessage> history,
            NanaToolScope scope,
            AiStreamCancellation cancellation
    ) {
        cancellation.throwIfCancelled();
        List<AiToolDefinition> definitions =
                scope == null
                        ? toolService.definitions(principal)
                        : toolService.definitions(principal, scope);
        List<AiChatMessage> messages = new ArrayList<>();
        messages.add(new AiChatMessage(
                "system",
                PROMPT.formatted(catalog(definitions))
        ));
        messages.addAll(history);
        try {
            AiToolSelection selection = aiConfigService.selectTool(
                    config,
                    messages,
                    List.of(new AiToolDefinition(
                            SUBMIT_INTENT,
                            "提交有证据约束的结构化对话状态",
                            SCHEMA
                    )),
                    SUBMIT_INTENT,
                    MAX_TOKENS,
                    cancellation
            );
            NanaIntentFrame parsed = SUBMIT_INTENT.equals(
                    selection.toolName()
            )
                    ? parse(selection.argumentsJson(), history)
                    : parseContent(selection.assistantContent(), history);
            if (parsed != null) {
                return mergeGroundedUpdates(parsed, history);
            }
        }
        catch (AiStreamCancelledException exception) {
            throw exception;
        }
        catch (RuntimeException exception) {
            LOGGER.warn(
                    "Dialogue understanding failed; using grounded reducer: {}",
                    exception.getClass().getSimpleName()
            );
        }
        return fallback(history);
    }

    private NanaIntentFrame parseContent(
            String content,
            List<AiChatMessage> history
    ) {
        if (content == null || content.isBlank()) {
            return null;
        }
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try {
            return parse(content.substring(start, end + 1), history);
        }
        catch (RuntimeException exception) {
            return null;
        }
    }

    private NanaIntentFrame parse(
            String raw,
            List<AiChatMessage> history
    ) {
        try {
            JsonNode root = objectMapper.readTree(raw);
            NanaIntentFrame.Intent intent = NanaIntentFrame.Intent.valueOf(
                    text(root, "intent", "UNKNOWN")
                            .toUpperCase(Locale.ROOT)
            );
            List<NanaIntentFrame.Slot> slots = new ArrayList<>();
            JsonNode slotNodes = root.path("slots");
            if (slotNodes.isArray()) {
                for (JsonNode node : slotNodes) {
                    String key = text(node, "key", "");
                    if (!ALLOWED_SLOTS.contains(key)) {
                        continue;
                    }
                    List<String> values = new ArrayList<>();
                    JsonNode valueNodes = node.path("values");
                    if (valueNodes.isArray()) {
                        valueNodes.forEach(value -> {
                            if (value.isTextual() && !value.asText().isBlank()) {
                                values.add(value.asText().trim());
                            }
                        });
                    }
                    slots.add(new NanaIntentFrame.Slot(
                            key,
                            values,
                            NanaIntentFrame.Operation.valueOf(
                                    text(node, "operation", "KEEP")
                            ),
                            NanaIntentFrame.Source.valueOf(
                                    text(node, "source", "MODEL_INFERENCE")
                            ),
                            NanaIntentFrame.Strength.valueOf(
                                    text(node, "strength", "CONTEXT")
                            ),
                            text(node, "evidence", "")
                    ));
                }
            }
            return new NanaIntentFrame(
                    intent,
                    root.path("confidence").asDouble(0.5D),
                    root.path("ambiguous").asBoolean(false),
                    text(root, "normalizedGoal", latestUser(history)),
                    slots
            );
        }
        catch (RuntimeException | java.io.IOException exception) {
            throw new IllegalArgumentException(
                    "Invalid dialogue state",
                    exception
            );
        }
    }

    private NanaIntentFrame mergeGroundedUpdates(
            NanaIntentFrame proposed,
            List<AiChatMessage> history
    ) {
        List<String> userMessages = history.stream()
                .filter(message -> "user".equals(message.role()))
                .map(AiChatMessage::content)
                .filter(content -> content != null && !content.isBlank())
                .toList();
        String latest = latestUser(history);
        Map<String, NanaIntentFrame.Slot> merged =
                new LinkedHashMap<>();
        for (NanaIntentFrame.Slot slot : proposed.slots()) {
            NanaIntentFrame.Slot grounded = ground(
                    slot,
                    latest,
                    userMessages
            );
            if (grounded != null) {
                merged.put(grounded.key(), grounded);
            }
        }
        groundedUpdates(latest).forEach(slot ->
                merged.put(slot.key(), slot)
        );
        inheritRequestedSlots(latest, userMessages, merged);
        NanaIntentFrame.Slot position = merged.get("position");
        NanaIntentFrame.Slot skills = merged.get("skills");
        if (position != null
                && skills != null
                && sameTerms(position.values(), skills.values())) {
            merged.remove("position");
        }
        NanaIntentFrame.Intent intent = groundedIntent(
                latest,
                proposed.intent()
        );
        boolean ambiguous = intent
                == NanaIntentFrame.Intent.JOB_SEARCH
                ? requiresJobClarification(intent, merged, latest)
                : intent == NanaIntentFrame.Intent.UNKNOWN
                && proposed.ambiguous();
        return new NanaIntentFrame(
                intent,
                proposed.confidence(),
                ambiguous,
                latest,
                List.copyOf(merged.values())
        );
    }

    private void inheritRequestedSlots(
            String latest,
            List<String> userMessages,
            Map<String, NanaIntentFrame.Slot> merged
    ) {
        if (!containsAny(latest, "沿用", "刚才", "之前", "还是")
                || userMessages.size() < 2) {
            return;
        }
        Map<String, NanaIntentFrame.Slot> previous =
                new LinkedHashMap<>();
        for (int index = 0; index < userMessages.size() - 1; index++) {
            groundedUpdates(userMessages.get(index)).forEach(slot ->
                    previous.put(slot.key(), slot)
            );
        }
        Set<String> requestedKeys;
        if (containsAny(latest, "技能", "技术栈", "能力")) {
            requestedKeys = Set.of("skills", "requiredSkills");
        }
        else if (containsAny(latest, "城市", "地点", "地区")) {
            requestedKeys = Set.of("city");
        }
        else {
            requestedKeys = previous.keySet();
        }
        for (String key : requestedKeys) {
            if (merged.containsKey(key)) {
                continue;
            }
            NanaIntentFrame.Slot slot = previous.get(key);
            if (slot == null
                    || slot.operation()
                    == NanaIntentFrame.Operation.CLEAR) {
                continue;
            }
            merged.put(key, new NanaIntentFrame.Slot(
                    key,
                    slot.values(),
                    NanaIntentFrame.Operation.KEEP,
                    NanaIntentFrame.Source.CONVERSATION,
                    slot.strength(),
                    slot.evidence()
            ));
        }
    }

    private NanaIntentFrame.Slot ground(
            NanaIntentFrame.Slot slot,
            String latest,
            List<String> userMessages
    ) {
        if ("position".equals(slot.key())
                && slot.values().stream().allMatch(value ->
                Set.of(
                        "岗位",
                        "职位",
                        "工作",
                        "岗位搜索",
                        "职位搜索"
                ).contains(value.trim()))) {
            return null;
        }
        if (!SENSITIVE_FILTERS.contains(slot.key())) {
            return slot;
        }
        String evidence = slot.evidence();
        boolean inLatest = containsIgnoreCase(latest, evidence);
        boolean inUserHistory = userMessages.stream().anyMatch(message ->
                containsIgnoreCase(message, evidence)
        );
        if (inLatest) {
            return new NanaIntentFrame.Slot(
                    slot.key(),
                    slot.values(),
                    slot.operation(),
                    NanaIntentFrame.Source.USER_EXPLICIT,
                    slot.strength(),
                    evidence
            );
        }
        if (inUserHistory) {
            return new NanaIntentFrame.Slot(
                    slot.key(),
                    slot.values(),
                    slot.operation(),
                    NanaIntentFrame.Source.CONVERSATION,
                    slot.strength(),
                    evidence
            );
        }
        if (slot.operation() == NanaIntentFrame.Operation.CLEAR) {
            return null;
        }
        return new NanaIntentFrame.Slot(
                slot.key(),
                slot.values(),
                slot.operation(),
                NanaIntentFrame.Source.MODEL_INFERENCE,
                NanaIntentFrame.Strength.CONTEXT,
                evidence
        );
    }

    private NanaIntentFrame fallback(List<AiChatMessage> history) {
        String latest = latestUser(history);
        String allUser = history.stream()
                .filter(message -> "user".equals(message.role()))
                .map(AiChatMessage::content)
                .filter(content -> content != null)
                .reduce("", (left, right) -> left + "\n" + right);
        String normalized = latest.toLowerCase(Locale.ROOT);
        NanaIntentFrame.Intent intent;
        if (normalized.contains("mcp")) {
            intent = NanaIntentFrame.Intent.MCP_ACTION;
        }
        else if (containsAny(normalized,
                "知识库", "根据文档", "从文档", "查文档",
                "文档中", "手册中", "规范中", "项目资料")) {
            intent = NanaIntentFrame.Intent.KNOWLEDGE_QUERY;
        }
        else if (containsAny(normalized,
                "岗位", "职位", "找工作", "工作推荐", "招聘")) {
            intent = NanaIntentFrame.Intent.JOB_SEARCH;
        }
        else if (containsAny(normalized,
                "沿用", "刚才", "之前", "还是")
                && containsAny(
                        allUser.toLowerCase(Locale.ROOT),
                        "岗位", "职位", "找工作", "工作推荐", "招聘"
                )) {
            intent = NanaIntentFrame.Intent.JOB_SEARCH;
        }
        else if (containsAny(normalized,
                "简历诊断", "诊断简历", "分析简历", "修改简历")) {
            intent = NanaIntentFrame.Intent.RESUME_DIAGNOSIS;
        }
        else {
            intent = NanaIntentFrame.Intent.GENERAL_CHAT;
        }
        Map<String, NanaIntentFrame.Slot> slots =
                new LinkedHashMap<>();
        if (containsAny(normalized, "沿用", "刚才", "之前", "还是")) {
            groundedUpdates(allUser).forEach(slot ->
                    slots.put(slot.key(), new NanaIntentFrame.Slot(
                            slot.key(),
                            slot.values(),
                            NanaIntentFrame.Operation.KEEP,
                            NanaIntentFrame.Source.CONVERSATION,
                            slot.strength(),
                            slot.evidence()
                    ))
            );
        }
        groundedUpdates(latest).forEach(slot ->
                slots.put(slot.key(), slot)
        );
        intent = groundedIntent(latest, intent);
        return new NanaIntentFrame(
                intent,
                0.72D,
                requiresJobClarification(intent, slots, latest),
                latest,
                List.copyOf(slots.values())
        );
    }

    private NanaIntentFrame.Intent groundedIntent(
            String latest,
            NanaIntentFrame.Intent proposed
    ) {
        String normalized = latest == null
                ? ""
                : latest.toLowerCase(Locale.ROOT);
        if (normalized.contains("mcp")) {
            return NanaIntentFrame.Intent.MCP_ACTION;
        }
        if (containsAny(
                normalized,
                "岗位",
                "职位",
                "找工作",
                "工作推荐",
                "招聘"
        )) {
            return NanaIntentFrame.Intent.JOB_SEARCH;
        }
        if (containsAny(
                normalized,
                "知识库",
                "根据文档",
                "从文档",
                "查文档",
                "文档中",
                "手册中",
                "规范中",
                "项目资料"
        )) {
            return NanaIntentFrame.Intent.KNOWLEDGE_QUERY;
        }
        if (normalized.contains("简历")
                && containsAny(
                normalized,
                "诊断",
                "分析",
                "修改",
                "优化",
                "评估"
        )) {
            return NanaIntentFrame.Intent.RESUME_DIAGNOSIS;
        }
        if (containsAny(
                normalized,
                "发邮件",
                "发送邮件",
                "自动发送"
        )) {
            return NanaIntentFrame.Intent.GENERAL_CHAT;
        }
        return proposed;
    }

    private boolean requiresJobClarification(
            NanaIntentFrame.Intent intent,
            Map<String, NanaIntentFrame.Slot> slots,
            String latest
    ) {
        if (intent != NanaIntentFrame.Intent.JOB_SEARCH) {
            return false;
        }
        if (containsAny(
                latest == null ? "" : latest,
                "调用岗位搜索",
                "调用职位搜索"
        )) {
            return false;
        }
        return !hasGroundedValue(slots.get("position"))
                && !hasGroundedValue(slots.get("skills"))
                && !hasGroundedValue(slots.get("requiredSkills"));
    }

    private boolean hasGroundedValue(NanaIntentFrame.Slot slot) {
        return slot != null
                && !slot.values().isEmpty()
                && slot.source()
                != NanaIntentFrame.Source.MODEL_INFERENCE;
    }

    private List<NanaIntentFrame.Slot> groundedUpdates(String message) {
        if (message == null || message.isBlank()) {
            return List.of();
        }
        List<NanaIntentFrame.Slot> result = new ArrayList<>();
        String lower = message.toLowerCase(Locale.ROOT);
        if (containsAny(lower,
                "全国", "所有城市", "城市不限", "地点不限")) {
            result.add(clear("city", matchingEvidence(
                    message,
                    "全国", "所有城市", "城市不限", "地点不限"
            )));
        }
        else {
            KNOWN_CITIES.stream()
                    .filter(message::contains)
                    .findFirst()
                    .ifPresent(city -> result.add(set(
                            "city",
                            List.of(city),
                            containsAny(message, "优先", "最好", "倾向")
                                    ? NanaIntentFrame.Strength.PREFERENCE
                                    : NanaIntentFrame.Strength.HARD,
                            city
                    )));
        }
        List<String> skills = KNOWN_SKILLS.stream()
                .filter(skill -> containsIgnoreCase(message, skill))
                .toList();
        if (!skills.isEmpty()) {
            boolean required = containsAny(
                    message,
                    "必须",
                    "缺一不可",
                    "同时要求"
            );
            result.add(set(
                    required ? "requiredSkills" : "skills",
                    skills,
                    required
                            ? NanaIntentFrame.Strength.HARD
                            : NanaIntentFrame.Strength.PREFERENCE,
                    String.join("、", skills)
            ));
        }
        if (containsAny(message, "学历不限", "不看学历", "无需学历")) {
            result.add(clear("education", matchingEvidence(
                    message, "学历不限", "不看学历", "无需学历"
            )));
        }
        else {
            for (Map.Entry<String, String> entry : Map.of(
                    "博士", "DOCTORATE",
                    "硕士", "MASTER",
                    "本科", "BACHELOR",
                    "大专", "COLLEGE"
            ).entrySet()) {
                if (message.contains(entry.getKey())) {
                    result.add(set(
                            "education",
                            List.of(entry.getValue()),
                            NanaIntentFrame.Strength.HARD,
                            entry.getKey()
                    ));
                    break;
                }
            }
        }
        if (containsAny(message, "经验不限", "不看经验", "无需经验")) {
            result.add(clear("experience", matchingEvidence(
                    message, "经验不限", "不看经验", "无需经验"
            )));
        }
        return result;
    }

    private NanaIntentFrame.Slot set(
            String key,
            List<String> values,
            NanaIntentFrame.Strength strength,
            String evidence
    ) {
        return new NanaIntentFrame.Slot(
                key,
                values,
                NanaIntentFrame.Operation.SET,
                NanaIntentFrame.Source.USER_EXPLICIT,
                strength,
                evidence
        );
    }

    private NanaIntentFrame.Slot clear(
            String key,
            String evidence
    ) {
        return new NanaIntentFrame.Slot(
                key,
                List.of(),
                NanaIntentFrame.Operation.CLEAR,
                NanaIntentFrame.Source.USER_EXPLICIT,
                NanaIntentFrame.Strength.HARD,
                evidence
        );
    }

    private String text(JsonNode node, String field, String fallback) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || !value.isTextual()
                || value.asText().isBlank()
                ? fallback
                : value.asText().trim();
    }

    private String latestUser(List<AiChatMessage> history) {
        for (int index = history.size() - 1; index >= 0; index--) {
            AiChatMessage message = history.get(index);
            if ("user".equals(message.role())
                    && message.content() != null
                    && !message.content().isBlank()) {
                return message.content().trim();
            }
        }
        return "理解并完成当前用户请求";
    }

    private String catalog(List<AiToolDefinition> definitions) {
        if (definitions.isEmpty()) {
            return "- 无运行时工具";
        }
        return definitions.stream()
                .map(definition -> "- " + definition.name()
                        + ": " + definition.description())
                .reduce((left, right) -> left + "\n" + right)
                .orElse("- 无运行时工具");
    }

    private boolean containsIgnoreCase(String value, String candidate) {
        return value != null
                && candidate != null
                && !candidate.isBlank()
                && value.toLowerCase(Locale.ROOT).contains(
                        candidate.toLowerCase(Locale.ROOT)
                );
    }

    private boolean containsAny(String value, String... candidates) {
        if (value == null) {
            return false;
        }
        for (String candidate : candidates) {
            if (value.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    private String matchingEvidence(
            String value,
            String... candidates
    ) {
        for (String candidate : candidates) {
            if (value.contains(candidate)) {
                return candidate;
            }
        }
        return "";
    }

    private boolean sameTerms(
            List<String> left,
            List<String> right
    ) {
        return normalizedTerms(left).equals(normalizedTerms(right));
    }

    private Set<String> normalizedTerms(List<String> values) {
        Set<String> terms = new LinkedHashSet<>();
        for (String value : values) {
            for (String part : value.split("[\\s,，、/|]+")) {
                String normalized = part
                        .replace("岗位", "")
                        .replace("职位", "")
                        .replace("工作", "")
                        .toLowerCase(Locale.ROOT);
                if (!normalized.isBlank()) {
                    terms.add(normalized);
                }
            }
        }
        return terms;
    }
}
