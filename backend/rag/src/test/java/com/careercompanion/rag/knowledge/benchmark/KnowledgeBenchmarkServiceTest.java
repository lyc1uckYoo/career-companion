package com.careercompanion.rag.knowledge.benchmark;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.rag.knowledge.access.KnowledgeAccessService;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.Channel;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.RankedChunk;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.RetrievalResult;
import com.careercompanion.rag.knowledge.search.KnowledgeHybridRetrievalService.SearchHit;
import com.careercompanion.rag.knowledge.search.KnowledgeQueryPlan;
import com.careercompanion.rag.knowledge.search.KnowledgeQueryUnderstandingService;
import com.careercompanion.rag.knowledge.search.KnowledgeReranker;
import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews.ChannelTrace;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeBenchmarkServiceTest {

    @Test
    void preservesKnowledgeAccessDenialForExplicitUnauthorizedBase() {
        KnowledgeQueryUnderstandingService understanding = mock(
                KnowledgeQueryUnderstandingService.class);
        KnowledgeHybridRetrievalService retrieval = mock(
                KnowledgeHybridRetrievalService.class);
        KnowledgeReranker reranker = mock(KnowledgeReranker.class);
        KnowledgeAccessService access = mock(KnowledgeAccessService.class);
        AuthenticatedPrincipal principal = principal();
        when(access.resolve(principal, List.of(99L)))
                .thenThrow(AuthorizationException.forbidden());
        KnowledgeBenchmarkService service = new KnowledgeBenchmarkService(
                understanding, retrieval, reranker, access);

        assertThatThrownBy(() -> service.evaluate(
                principal,
                new KnowledgeBenchmarkService.Request(
                        "管理员内部规则",
                        List.of(99L),
                        5,
                        KnowledgeBenchmarkMode.EXACT,
                        List.of()
                )
        )).isInstanceOf(AuthorizationException.class);

        verify(understanding, never()).understand(any(), any());
        verify(retrieval, never()).retrieve(any(), any(), anyInt(), any());
        verify(reranker, never()).rerank(any(), any());
    }

    @Test
    void exactModeSelectsOnlyExactAndDoesNotRerank() {
        Fixture fixture = fixture();

        var response = fixture.service.evaluate(
                principal(),
                new KnowledgeBenchmarkService.Request(
                        "职位发布规范",
                        List.of(1L),
                        5,
                        KnowledgeBenchmarkMode.EXACT,
                        List.of()
                )
        );

        verify(fixture.retrieval).retrieve(
                fixture.plan,
                List.of(1L),
                5,
                EnumSet.of(Channel.EXACT)
        );
        verify(fixture.reranker, never()).rerank(any(), any());
        assertThat(response.chunks())
                .extracting(KnowledgeBenchmarkService.Chunk::chunkId)
                .containsExactly("chunk-1");
        assertThat(response.channels())
                .extracting(ChannelTrace::channel)
                .containsExactly("EXACT");
    }

    @Test
    void hybridRerankRunsAllChannelsAndTheReranker() {
        Fixture fixture = fixture();
        RankedChunk reranked = new RankedChunk(
                fixture.chunk.hit(),
                0.99D,
                fixture.chunk.channelScores()
        );
        when(fixture.reranker.rerank(
                fixture.plan,
                List.of(fixture.chunk)
        )).thenReturn(List.of(reranked));

        var response = fixture.service.evaluate(
                principal(),
                new KnowledgeBenchmarkService.Request(
                        "职位发布规范",
                        List.of(1L),
                        1,
                        KnowledgeBenchmarkMode.HYBRID_RERANK,
                        List.of()
                )
        );

        verify(fixture.retrieval).retrieve(
                fixture.plan,
                List.of(1L),
                12,
                EnumSet.allOf(Channel.class)
        );
        verify(fixture.reranker).rerank(
                fixture.plan,
                List.of(fixture.chunk)
        );
        assertThat(response.chunks()).singleElement()
                .extracting(KnowledgeBenchmarkService.Chunk::score)
                .isEqualTo(0.99D);
    }

    private Fixture fixture() {
        KnowledgeQueryUnderstandingService understanding = mock(
                KnowledgeQueryUnderstandingService.class);
        KnowledgeHybridRetrievalService retrieval = mock(
                KnowledgeHybridRetrievalService.class);
        KnowledgeReranker reranker = mock(KnowledgeReranker.class);
        KnowledgeAccessService access = mock(KnowledgeAccessService.class);
        KnowledgeQueryPlan plan = new KnowledgeQueryPlan(
                "职位发布规范",
                "职位发布规范",
                List.of("职位发布规范"),
                List.of("职位", "规范"),
                false,
                "无需补全"
        );
        RankedChunk chunk = new RankedChunk(
                new SearchHit(
                        "chunk-1",
                        1D,
                        "职位信息必须真实",
                        1L,
                        "企业招聘规范",
                        10L,
                        11L,
                        0,
                        "job-posting-rules.md",
                        "http://localhost/knowledge/job-posting-rules.md"
                ),
                0.8D,
                Map.of("EXACT", 1D)
        );
        when(access.resolve(any(), eq(List.of(1L))))
                .thenReturn(List.of(1L));
        when(understanding.understand(eq("职位发布规范"), eq(List.of())))
                .thenReturn(plan);
        when(retrieval.retrieve(
                eq(plan),
                eq(List.of(1L)),
                anyInt(),
                any()
        )).thenReturn(new RetrievalResult(
                List.of(chunk),
                List.of(new ChannelTrace(
                        "EXACT", "SUCCEEDED", 1, 1L, null
                ))
        ));
        return new Fixture(
                new KnowledgeBenchmarkService(
                        understanding, retrieval, reranker, access),
                retrieval,
                reranker,
                plan,
                chunk
        );
    }

    private AuthenticatedPrincipal principal() {
        return new AuthenticatedPrincipal(
                1001L,
                PrincipalType.USER,
                "demo",
                List.of("USER")
        );
    }

    private record Fixture(
            KnowledgeBenchmarkService service,
            KnowledgeHybridRetrievalService retrieval,
            KnowledgeReranker reranker,
            KnowledgeQueryPlan plan,
            RankedChunk chunk
    ) {
    }
}
