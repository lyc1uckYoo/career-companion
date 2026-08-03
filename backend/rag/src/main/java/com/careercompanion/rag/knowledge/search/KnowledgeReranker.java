package com.careercompanion.rag.knowledge.search;

import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiStreamCancellation;
import com.careercompanion.ai.AiToolDefinition;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.RankedChunk;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Profile("identity")
public class KnowledgeReranker {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            KnowledgeReranker.class
    );
    private static final String TOOL_NAME = "submit_relevance_scores";
    private static final int MAX_CANDIDATES = 15;
    private static final String SCHEMA = """
            {
              "type":"object",
              "additionalProperties":false,
              "required":["scores"],
              "properties":{
                "scores":{
                  "type":"array","maxItems":15,
                  "items":{
                    "type":"object","additionalProperties":false,
                    "required":["chunkId","relevance"],
                    "properties":{
                      "chunkId":{"type":"string","minLength":1,"maxLength":64},
                      "relevance":{
                        "type":"number","minimum":0,"maximum":1
                      }
                    }
                  }
                }
              }
            }
            """;

    private final AiConfigService aiConfigService;
    private final ObjectMapper objectMapper;

    public KnowledgeReranker(
            AiConfigService aiConfigService,
            ObjectMapper objectMapper
    ) {
        this.aiConfigService = aiConfigService;
        this.objectMapper = objectMapper;
    }

    public List<RankedChunk> rerank(
            KnowledgeQueryPlan plan,
            List<RankedChunk> candidates
    ) {
        if (candidates.size() < 2) {
            return candidates;
        }
        List<RankedChunk> selected = candidates.stream()
                .limit(MAX_CANDIDATES)
                .toList();
        try {
            AiToolSelection selection = aiConfigService.selectTool(
                    aiConfigService.currentConfig(),
                    List.of(
                            new AiChatMessage(
                                    "system",
                                    """
                                    你是知识检索重排器。只根据用户问题与候选片段的内容相关性打分，
                                    必须调用 submit_relevance_scores。0 表示无关，1 表示直接完整回答。
                                    不得因为候选顺序、文档名称或已有召回分数而抬高得分。
                                    """
                            ),
                            new AiChatMessage(
                                    "user",
                                    rerankPrompt(plan, selected)
                            )
                    ),
                    List.of(new AiToolDefinition(
                            TOOL_NAME,
                            "提交每个候选分块与问题的相关性分数",
                            SCHEMA
                    )),
                    TOOL_NAME,
                    1200,
                    new AiStreamCancellation()
            );
            if (!TOOL_NAME.equals(selection.toolName())) {
                return candidates;
            }
            Map<String, Double> scores = parse(selection.argumentsJson());
            if (scores.isEmpty()) {
                return candidates;
            }
            return candidates.stream()
                    .map(candidate -> new RankedChunk(
                            candidate.hit(),
                            combined(
                                    candidate,
                                    scores.get(candidate.hit().chunkId())
                            ),
                            candidate.channelScores()
                    ))
                    .sorted(Comparator.comparingDouble(
                            RankedChunk::fusedScore).reversed())
                    .toList();
        }
        catch (RuntimeException exception) {
            LOGGER.warn(
                    "Knowledge rerank failed; keeping RRF order: {}",
                    exception.getClass().getSimpleName()
            );
            return candidates;
        }
    }

    private String rerankPrompt(
            KnowledgeQueryPlan plan,
            List<RankedChunk> candidates
    ) {
        StringBuilder prompt = new StringBuilder()
                .append("独立问题：")
                .append(plan.standaloneQuery())
                .append("\n子问题：")
                .append(String.join("；", plan.subQuestions()))
                .append("\n\n候选片段：\n");
        for (RankedChunk candidate : candidates) {
            prompt.append("\nchunkId=")
                    .append(candidate.hit().chunkId())
                    .append("\n")
                    .append(truncate(candidate.hit().content(), 900))
                    .append("\n");
        }
        return prompt.toString();
    }

    private Map<String, Double> parse(String json) {
        try {
            JsonNode scores = objectMapper.readTree(json).path("scores");
            if (!scores.isArray()) {
                return Map.of();
            }
            Map<String, Double> result = new HashMap<>();
            for (JsonNode item : scores) {
                String id = item.path("chunkId").asText("").trim();
                if (!id.isBlank()) {
                    result.put(
                            id,
                            Math.max(0D, Math.min(
                                    1D,
                                    item.path("relevance").asDouble(0D)
                            ))
                    );
                }
            }
            return Map.copyOf(result);
        }
        catch (Exception exception) {
            return Map.of();
        }
    }

    private double combined(RankedChunk candidate, Double llmScore) {
        if (llmScore == null) {
            return candidate.fusedScore() * 0.55D;
        }
        return candidate.fusedScore() * 0.55D + llmScore * 0.45D;
    }

    private String truncate(String value, int maxCodePoints) {
        String normalized = value == null ? "" : value.trim();
        int count = normalized.codePointCount(0, normalized.length());
        if (count <= maxCodePoints) {
            return normalized;
        }
        return normalized.substring(
                0,
                normalized.offsetByCodePoints(0, maxCodePoints)
        );
    }
}
