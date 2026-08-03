package com.careercompanion.rag.knowledge.search;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.RankedChunk;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.SearchHit;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KnowledgeRerankerTest {

    @Test
    void appliesGroundedModelScoresAndReturnsFinalRelevanceScore() {
        AiConfigService ai = mock(AiConfigService.class);
        when(ai.currentConfig()).thenReturn(new AiCallConfig(
                "bailian", "qwen", "https://example.test", "key"));
        when(ai.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenReturn(new AiToolSelection(
                "call-1",
                "submit_relevance_scores",
                """
                {
                  "scores":[
                    {"chunkId":"chunk-1","relevance":0.1},
                    {"chunkId":"chunk-2","relevance":0.98}
                  ]
                }
                """,
                null
        ));
        KnowledgeReranker reranker =
                new KnowledgeReranker(ai, new ObjectMapper());
        KnowledgeQueryPlan plan = new KnowledgeQueryPlan(
                "failure recovery",
                "failure recovery",
                List.of("failure recovery"),
                List.of("failure", "recovery"),
                false,
                "simple"
        );

        List<RankedChunk> result = reranker.rerank(
                plan,
                List.of(
                        chunk("chunk-1", 1D),
                        chunk("chunk-2", 0.7D)
                )
        );

        assertThat(result)
                .extracting(value -> value.hit().chunkId())
                .containsExactly("chunk-2", "chunk-1");
        assertThat(result.get(0).fusedScore())
                .isGreaterThan(result.get(1).fusedScore())
                .isLessThan(1D);
    }

    private RankedChunk chunk(String id, double score) {
        return new RankedChunk(
                new SearchHit(
                        id,
                        score,
                        "content",
                        1L,
                        "base",
                        2L,
                        3L,
                        0,
                        "guide.md",
                        "https://example.test/guide"
                ),
                score,
                Map.of("VECTOR", score)
        );
    }
}
