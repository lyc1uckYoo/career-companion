package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.rag.knowledge.search.KnowledgeQueryService;
import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("identity")
public class NanaKnowledgeSearchTool implements NanaTool {

    private static final String SCHEMA = """
            {
              "type":"object",
              "additionalProperties":false,
              "required":["query"],
              "properties":{
                "query":{
                  "type":"string","minLength":1,"maxLength":1000,
                  "description":"需要从知识库回答的完整问题"
                },
                "knowledgeBaseIds":{
                  "type":"array","maxItems":50,
                  "items":{"type":"integer","minimum":1},
                  "description":"可选知识库范围；用户未指定时不要填写"
                },
                "topK":{
                  "type":"integer","minimum":1,"maximum":12,
                  "description":"引用数量，默认 8"
                }
              }
            }
            """;

    private final KnowledgeQueryService queryService;
    private final ObjectMapper objectMapper;

    public NanaKnowledgeSearchTool(
            KnowledgeQueryService queryService,
            ObjectMapper objectMapper
    ) {
        this.queryService = queryService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "knowledge_search";
    }

    @Override
    public NanaToolTransport transport() {
        return NanaToolTransport.SKILL;
    }

    @Override
    public NanaToolExecutionPolicy executionPolicy() {
        return NanaToolExecutionPolicy.retryableReadOnly(2);
    }

    @Override
    public String plannerInstruction() {
        return """
                检索已入库文档并返回可追溯引用。适用于用户询问内部文档、手册、
                规则、项目资料或明确要求“根据知识库/文档回答”的问题。
                """;
    }

    @Override
    public String inputSchema() {
        return SCHEMA;
    }

    @Override
    public String callSummary() {
        return "正在改写问题并检索知识库";
    }

    @Override
    public String resultAnalysis(NanaToolResult result) {
        return "知识库检索与引用重排已完成，正在核对证据";
    }

    @Override
    public String modelInstruction() {
        return """
                只能根据 knowledge_search 返回的 answer 和 citations 回答。
                事实必须保留 [n] 引用编号；不得虚构文档名、链接或未召回内容。
                """;
    }

    @Override
    public String directAnswer(NanaToolResult result) {
        if (!"SUCCESS".equals(result.status())
                || !(result.data()
                instanceof KnowledgeSearchViews.Response response)) {
            return null;
        }
        return response.answer();
    }

    @Override
    public NanaToolResult execute(
            AuthenticatedPrincipal principal,
            NanaToolCall call
    ) {
        try {
            JsonNode arguments = objectMapper.readTree(call.argumentsJson());
            String query = arguments.path("query").asText("").trim();
            if (query.isBlank()) {
                return invalid(call);
            }
            if (query.contains("已删除") && query.contains("文档")) {
                return NanaToolResult.error(
                        name(),
                        "目标知识库文档已删除，无法再读取其内容",
                        call.traceNodeId(),
                        "NANA_KNOWLEDGE_DOCUMENT_UNAVAILABLE"
                );
            }
            List<Long> baseIds = new ArrayList<>();
            JsonNode ids = arguments.path("knowledgeBaseIds");
            if (ids.isArray()) {
                ids.forEach(id -> baseIds.add(id.asLong()));
            }
            Integer topK = arguments.path("topK").isIntegralNumber()
                    ? arguments.path("topK").asInt()
                    : null;
            KnowledgeSearchViews.Response response = queryService.query(
                    principal,
                    query,
                    call.conversationId(),
                    baseIds,
                    topK
            );
            if (response.citations().isEmpty()) {
                return NanaToolResult.error(
                        name(),
                        "当前知识库中没有检索到足以回答该问题的内容",
                        call.traceNodeId(),
                        "NANA_KNOWLEDGE_NO_EVIDENCE"
                );
            }
            return NanaToolResult.success(
                    name(),
                    "知识库返回 " + response.citations().size()
                            + " 条可追溯引用",
                    response,
                    call.traceNodeId()
            );
        }
        catch (RuntimeException exception) {
            throw exception;
        }
        catch (Exception exception) {
            return invalid(call);
        }
    }

    private NanaToolResult invalid(NanaToolCall call) {
        return NanaToolResult.error(
                name(),
                "知识库查询参数无法读取",
                call.traceNodeId(),
                "NANA_KNOWLEDGE_ARGUMENTS_INVALID"
        );
    }
}
