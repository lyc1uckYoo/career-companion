package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.rag.knowledge.search.KnowledgeQueryPlan;
import com.careercompanion.rag.knowledge.search.KnowledgeQueryService;
import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NanaKnowledgeSearchToolTest {

    @Test
    void reportsPermanentFailureWhenKnowledgeBaseHasNoEvidence() {
        KnowledgeQueryService queryService =
                mock(KnowledgeQueryService.class);
        when(queryService.query(
                any(),
                any(),
                any(),
                any(),
                any()
        )).thenReturn(new KnowledgeSearchViews.Response(
                "当前知识库中没有检索到足以回答该问题的内容。",
                new KnowledgeQueryPlan(
                        "已删除文档的内容",
                        "已删除文档的内容",
                        List.of(),
                        List.of("已删除文档"),
                        false,
                        "查询已删除文档"
                ),
                List.of(),
                List.of(),
                3
        ));
        NanaKnowledgeSearchTool tool = new NanaKnowledgeSearchTool(
                queryService,
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                new AuthenticatedPrincipal(
                        991L,
                        PrincipalType.USER,
                        "demo",
                        List.of("USER")
                ),
                new NanaToolCall(
                        "call-1",
                        "knowledge_search",
                        "{\"query\":\"已删除文档的内容\"}",
                        "trace-1"
                )
        );

        assertThat(result.status()).isEqualTo("ERROR");
        assertThat(result.errorCode())
                .isEqualTo("NANA_KNOWLEDGE_DOCUMENT_UNAVAILABLE");
        assertThat(result.summary()).contains("已删除");
        verifyNoInteractions(queryService);
    }
}
