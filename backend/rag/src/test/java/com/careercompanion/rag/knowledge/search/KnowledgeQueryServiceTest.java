package com.careercompanion.rag.knowledge.search;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.rag.knowledge.access.KnowledgeAccessService;
import com.careercompanion.rag.nana.application.NanaConversationService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class KnowledgeQueryServiceTest {

    @Test
    void rejectsUnauthorizedExplicitBaseBeforeCallingTheModelOrRetrieval() {
        NanaConversationService conversations =
                mock(NanaConversationService.class);
        KnowledgeQueryUnderstandingService understanding =
                mock(KnowledgeQueryUnderstandingService.class);
        KnowledgeHybridRetrievalService retrieval =
                mock(KnowledgeHybridRetrievalService.class);
        KnowledgeReranker reranker = mock(KnowledgeReranker.class);
        KnowledgeAnswerService answers = mock(KnowledgeAnswerService.class);
        KnowledgeAccessService access = new KnowledgeAccessService(
                (principalId, principalType) -> List.of(10L)
        );
        KnowledgeQueryService service = new KnowledgeQueryService(
                conversations,
                understanding,
                retrieval,
                reranker,
                answers,
                access
        );

        assertThatThrownBy(() -> service.query(
                new AuthenticatedPrincipal(
                        7L, PrincipalType.USER, "applicant", List.of()),
                "企业内部审核规则",
                null,
                List.of(99L),
                5
        )).isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(understanding, retrieval, reranker, answers);
    }
}
