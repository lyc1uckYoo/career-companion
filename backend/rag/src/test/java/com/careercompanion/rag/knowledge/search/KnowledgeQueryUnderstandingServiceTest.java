package com.careercompanion.rag.knowledge.search;

import com.careercompanion.ai.AiCallConfig;
import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.ai.AiToolSelection;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KnowledgeQueryUnderstandingServiceTest {

    @Test
    void resolvesConversationReferenceAndDecomposesComplexQuestion() {
        AiConfigService ai = mock(AiConfigService.class);
        when(ai.currentConfig()).thenReturn(new AiCallConfig(
                "bailian", "qwen", "https://example.test", "key"));
        when(ai.selectTool(
                any(), any(), any(), any(), anyInt(), any()
        )).thenReturn(new AiToolSelection(
                "call-1",
                "submit_knowledge_query_plan",
                """
                {
                  "standaloneQuery":"Milvus 增量索引如何更新，以及失败后如何恢复",
                  "subQuestions":[
                    "Milvus 增量索引如何更新",
                    "索引失败后如何恢复"
                  ],
                  "keywords":["Milvus","增量索引","失败恢复"],
                  "contextResolved":true,
                  "summary":"补全了上文的 Milvus 主体并拆成两个问题"
                }
                """,
                null
        ));
        KnowledgeQueryUnderstandingService service =
                new KnowledgeQueryUnderstandingService(ai, new ObjectMapper());

        KnowledgeQueryPlan plan = service.understand(
                "那它怎么更新，失败了怎么办？",
                List.of(
                        new AiChatMessage(
                                "user",
                                "刚才说的 Milvus 索引链路是什么？"
                        ),
                        new AiChatMessage(
                                "assistant",
                                "它负责保存文档分块向量。"
                        )
                )
        );

        assertThat(plan.contextResolved()).isTrue();
        assertThat(plan.standaloneQuery()).contains("Milvus", "失败");
        assertThat(plan.subQuestions()).hasSize(2);
        assertThat(plan.keywords())
                .containsExactly("Milvus", "增量索引", "失败恢复");
    }

    @Test
    void fallsBackToOriginalQueryWhenModelFails() {
        AiConfigService ai = mock(AiConfigService.class);
        when(ai.currentConfig()).thenThrow(
                new IllegalStateException("model unavailable"));
        KnowledgeQueryUnderstandingService service =
                new KnowledgeQueryUnderstandingService(ai, new ObjectMapper());

        KnowledgeQueryPlan plan = service.understand(
                "Spring Boot 事务传播机制",
                List.of()
        );

        assertThat(plan.standaloneQuery())
                .isEqualTo("Spring Boot 事务传播机制");
        assertThat(plan.subQuestions())
                .containsExactly("Spring Boot 事务传播机制");
        assertThat(plan.keywords()).isNotEmpty();
    }
}
