package com.careercompanion.rag.knowledge.search;

import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews.Citation;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KnowledgeAnswerServiceTest {

    @Test
    void removesFabricatedCitationNumbersAndKeepsARealReference() {
        AiConfigService ai = mock(AiConfigService.class);
        when(ai.generate(any(), anyString())).thenReturn(
                "企业必须公开审核员手机号 [99]。"
        );
        KnowledgeAnswerService service = new KnowledgeAnswerService(ai);

        String answer = service.answer(plan(), List.of(citation(1)));

        assertThat(answer)
                .doesNotContain("[99]")
                .contains("[1]");
    }

    private KnowledgeQueryPlan plan() {
        return new KnowledgeQueryPlan(
                "企业职位如何通过审核",
                "企业职位如何通过审核",
                List.of("企业职位如何通过审核"),
                List.of("企业", "职位", "审核"),
                false,
                "无需补全"
        );
    }

    private Citation citation(int number) {
        return new Citation(
                number,
                "chunk-1",
                0.9D,
                "企业应提交真实、完整且可验证的职位信息。",
                1L,
                "企业招聘规范",
                2L,
                3L,
                0,
                "职位发布规范.md",
                "https://example.test/enterprise/job-policy",
                Map.of("KEYWORD", 1D)
        );
    }
}
