package com.careercompanion.rag.knowledge.search;

import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Profile("identity")
public class KnowledgeQueryUnderstandingService {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            KnowledgeQueryUnderstandingService.class
    );
    private static final String TOOL_NAME = "submit_knowledge_query_plan";
    private static final int MAX_HISTORY_MESSAGES = 12;
    private static final int MAX_SUB_QUESTIONS = 4;
    private static final int MAX_KEYWORDS = 12;
    private static final Pattern TOKEN = Pattern.compile(
            "[\\p{IsHan}]{2,8}|[A-Za-z][A-Za-z0-9+#.\\-]{1,30}"
    );
    private static final Set<String> STOP_WORDS = Set.of(
            "什么", "怎么", "如何", "为什么", "哪些", "这个", "那个",
            "一下", "请问", "可以", "需要", "相关", "介绍", "说明",
            "the", "and", "for", "with", "what", "how"
    );
    private static final String SCHEMA = """
            {
              "type":"object",
              "additionalProperties":false,
              "required":[
                "standaloneQuery","subQuestions","keywords",
                "contextResolved","summary"
              ],
              "properties":{
                "standaloneQuery":{
                  "type":"string","minLength":1,"maxLength":1000
                },
                "subQuestions":{
                  "type":"array","minItems":1,"maxItems":4,
                  "items":{"type":"string","minLength":1,"maxLength":500}
                },
                "keywords":{
                  "type":"array","minItems":1,"maxItems":12,
                  "items":{"type":"string","minLength":1,"maxLength":80}
                },
                "contextResolved":{"type":"boolean"},
                "summary":{"type":"string","minLength":1,"maxLength":300}
              }
            }
            """;
    private static final String SYSTEM_PROMPT = """
            你是知识库检索的查询理解器，不回答问题，只能调用
            submit_knowledge_query_plan 输出检索计划。

            结合对话历史理解当前问题：
            1. 将代词、省略和“上一个/刚才那个”等指代补全为可独立检索的问题；
            2. 保留用户明确的实体、数字、时间、否定和限定条件，不得编造；
            3. 复合问题拆为最多 4 个互不重复、可独立检索的子问题；
            4. keywords 只保留对精确/全文检索有区分度的实体、术语和关键短语；
            5. 如果无需历史也能理解，contextResolved=false；
            6. summary 简短说明改写或拆解结果，不输出思维过程。
            """;

    private final AiConfigService aiConfigService;
    private final ObjectMapper objectMapper;

    public KnowledgeQueryUnderstandingService(
            AiConfigService aiConfigService,
            ObjectMapper objectMapper
    ) {
        this.aiConfigService = aiConfigService;
        this.objectMapper = objectMapper;
    }

    public KnowledgeQueryPlan understand(
            String query,
            List<AiChatMessage> history
    ) {
        String original = normalize(query, 1000);
        List<AiChatMessage> messages = new ArrayList<>();
        messages.add(new AiChatMessage("system", SYSTEM_PROMPT));
        if (history != null && !history.isEmpty()) {
            int from = Math.max(0, history.size() - MAX_HISTORY_MESSAGES);
            messages.addAll(history.subList(from, history.size()));
        }
        if (messages.size() == 1
                || !"user".equals(messages.get(messages.size() - 1).role())
                || !original.equals(
                messages.get(messages.size() - 1).content().trim())) {
            messages.add(new AiChatMessage("user", original));
        }
        try {
            AiToolSelection selection = aiConfigService.selectTool(
                    aiConfigService.currentConfig(),
                    messages,
                    List.of(new AiToolDefinition(
                            TOOL_NAME,
                            "提交经过上下文补全和复杂问题拆解的知识库检索计划",
                            SCHEMA
                    )),
                    TOOL_NAME,
                    1200,
                    new AiStreamCancellation()
            );
            if (TOOL_NAME.equals(selection.toolName())) {
                KnowledgeQueryPlan parsed = parse(
                        original,
                        selection.argumentsJson()
                );
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        catch (RuntimeException exception) {
            LOGGER.warn(
                    "Knowledge query understanding failed; using grounded fallback: {}",
                    exception.getClass().getSimpleName()
            );
        }
        return fallback(original);
    }

    private KnowledgeQueryPlan parse(String original, String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            String standalone = normalize(
                    root.path("standaloneQuery").asText(original),
                    1000
            );
            List<String> subQuestions = texts(
                    root.path("subQuestions"),
                    MAX_SUB_QUESTIONS,
                    500
            );
            if (subQuestions.isEmpty()) {
                subQuestions = List.of(standalone);
            }
            List<String> derived = splitComplexClauses(standalone);
            List<String> originalClauses = splitComplexClauses(original);
            if (originalClauses.size() > derived.size()) {
                derived = originalClauses;
            }
            if (derived.size() > subQuestions.size()) {
                subQuestions = derived;
            }
            List<String> keywords = texts(
                    root.path("keywords"),
                    MAX_KEYWORDS,
                    80
            );
            if (keywords.isEmpty()) {
                keywords = fallbackKeywords(standalone);
            }
            return new KnowledgeQueryPlan(
                    original,
                    standalone,
                    subQuestions,
                    keywords,
                    root.path("contextResolved").asBoolean(false),
                    normalize(
                            root.path("summary").asText("已生成检索计划"),
                            300
                    )
            );
        }
        catch (RuntimeException exception) {
            return null;
        }
        catch (Exception exception) {
            return null;
        }
    }

    private KnowledgeQueryPlan fallback(String original) {
        return new KnowledgeQueryPlan(
                original,
                original,
                List.of(original),
                fallbackKeywords(original),
                false,
                "模型改写不可用，使用原始问题执行检索"
        );
    }

    private List<String> fallbackKeywords(String query) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        Matcher matcher = TOKEN.matcher(query);
        while (matcher.find() && values.size() < MAX_KEYWORDS) {
            String value = matcher.group().trim();
            if (!STOP_WORDS.contains(value.toLowerCase())) {
                values.add(value);
            }
        }
        if (values.isEmpty()) {
            values.add(query);
        }
        return List.copyOf(values);
    }

    private List<String> texts(
            JsonNode node,
            int maxItems,
            int maxLength
    ) {
        if (!node.isArray()) {
            return List.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (JsonNode item : node) {
            if (result.size() >= maxItems) {
                break;
            }
            if (!item.isTextual()) {
                continue;
            }
            String value = normalize(item.asText(), maxLength);
            if (!value.isBlank()) {
                result.add(value);
            }
        }
        return List.copyOf(result);
    }

    private List<String> splitComplexClauses(String query) {
        LinkedHashSet<String> clauses = new LinkedHashSet<>();
        for (String part : query.split("[？?；;。]+")) {
            String value = normalize(part, 500);
            if (value.codePointCount(0, value.length()) >= 3) {
                clauses.add(value);
            }
            if (clauses.size() >= MAX_SUB_QUESTIONS) {
                break;
            }
        }
        return clauses.size() > 1 ? List.copyOf(clauses) : List.of();
    }

    private String normalize(String value, int maxCodePoints) {
        String normalized = value == null
                ? ""
                : value.trim().replaceAll("\\s+", " ");
        if (normalized.isBlank()) {
            return "";
        }
        int count = normalized.codePointCount(0, normalized.length());
        if (count <= maxCodePoints) {
            return normalized;
        }
        int end = normalized.offsetByCodePoints(0, maxCodePoints);
        return normalized.substring(0, end);
    }
}
