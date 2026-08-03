package com.careercompanion.rag.knowledge.search;

import com.careercompanion.rag.knowledge.search.KnowledgeSearchMapper.SearchRow;
import com.careercompanion.rag.knowledge.vector.EmbeddingGateway;
import com.careercompanion.rag.knowledge.vector.KnowledgeVectorStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.EnumSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeHybridRetrievalServiceTest {

    private final ExecutorService executor = Executors.newFixedThreadPool(3);

    @AfterEach
    void closeExecutor() {
        executor.shutdownNow();
    }

    @Test
    void runsThreeChannelsFusesDuplicatesAndRejectsStaleVectors() {
        KnowledgeSearchMapper mapper = mock(KnowledgeSearchMapper.class);
        EmbeddingGateway embeddings = mock(EmbeddingGateway.class);
        KnowledgeVectorStore vectors = mock(KnowledgeVectorStore.class);
        SearchRow shared = row("chunk-1", "Milvus 支持向量检索", 3D);
        SearchRow keywordOnly = row(
                "chunk-2",
                "增量更新会替换文档当前版本",
                2D
        );
        when(mapper.exact(anyString(), any(), anyInt()))
                .thenReturn(List.of(shared));
        when(mapper.keyword(anyString(), any(), anyInt()))
                .thenReturn(List.of(shared, keywordOnly));
        when(embeddings.embed(any())).thenReturn(
                List.of(new float[]{0.1F, 0.2F, 0.3F}));
        when(vectors.search(any(), any(), anyInt())).thenReturn(List.of(
                new KnowledgeVectorStore.VectorMatch(
                        "chunk-2", 0.92D, keywordOnly.content(), Map.of()),
                new KnowledgeVectorStore.VectorMatch(
                        "stale-chunk", 0.99D, "旧版本", Map.of())
        ));
        when(mapper.activeByIds(any(), any())).thenReturn(
                List.of(keywordOnly));
        KnowledgeHybridRetrievalService service =
                new KnowledgeHybridRetrievalService(
                        mapper, embeddings, vectors, executor);
        KnowledgeQueryPlan plan = new KnowledgeQueryPlan(
                "Milvus 如何增量更新",
                "Milvus 如何增量更新",
                List.of("Milvus 如何增量更新"),
                List.of("Milvus", "增量更新"),
                false,
                "无需补全"
        );

        var result = service.retrieve(plan, List.of(1L), 5);

        assertThat(result.chunks())
                .extracting(chunk -> chunk.hit().chunkId())
                .containsExactlyInAnyOrder("chunk-1", "chunk-2")
                .doesNotContain("stale-chunk");
        assertThat(result.chunks().get(0).channelScores()).hasSize(2);
        assertThat(result.channels())
                .extracting(KnowledgeSearchViews.ChannelTrace::channel)
                .containsExactly("EXACT", "KEYWORD", "VECTOR");
        assertThat(result.channels())
                .allMatch(trace -> "SUCCEEDED".equals(trace.status()));
    }

    @Test
    void emptyAuthorizedScopeReturnsNoResultsWithoutCallingAnyChannel() {
        KnowledgeSearchMapper mapper = mock(KnowledgeSearchMapper.class);
        EmbeddingGateway embeddings = mock(EmbeddingGateway.class);
        KnowledgeVectorStore vectors = mock(KnowledgeVectorStore.class);
        KnowledgeHybridRetrievalService service =
                new KnowledgeHybridRetrievalService(
                        mapper, embeddings, vectors, executor);
        KnowledgeQueryPlan plan = new KnowledgeQueryPlan(
                "管理员内部规则",
                "管理员内部规则",
                List.of("管理员内部规则"),
                List.of("管理员", "规则"),
                false,
                "无需补全"
        );

        var result = service.retrieve(plan, List.of(), 5);

        assertThat(result.chunks()).isEmpty();
        assertThat(result.channels()).isEmpty();
        verify(mapper, never()).exact(anyString(), any(), anyInt());
        verify(mapper, never()).keyword(anyString(), any(), anyInt());
        verify(embeddings, never()).embed(any());
        verify(vectors, never()).search(any(), any(), anyInt());
    }

    @Test
    void exactModeDoesNotCallKeywordEmbeddingOrVectorStore() {
        KnowledgeSearchMapper mapper = mock(KnowledgeSearchMapper.class);
        EmbeddingGateway embeddings = mock(EmbeddingGateway.class);
        KnowledgeVectorStore vectors = mock(KnowledgeVectorStore.class);
        SearchRow exact = row("chunk-exact", "职位发布规范", 1D);
        when(mapper.exact(anyString(), any(), anyInt()))
                .thenReturn(List.of(exact));
        KnowledgeHybridRetrievalService service =
                new KnowledgeHybridRetrievalService(
                        mapper, embeddings, vectors, executor);

        var result = service.retrieve(
                plan(),
                List.of(1L),
                5,
                EnumSet.of(KnowledgeHybridRetrievalService.Channel.EXACT)
        );

        assertThat(result.chunks())
                .extracting(chunk -> chunk.hit().chunkId())
                .containsExactly("chunk-exact");
        assertThat(result.channels())
                .extracting(KnowledgeSearchViews.ChannelTrace::channel)
                .containsExactly("EXACT");
        verify(mapper, never()).keyword(anyString(), any(), anyInt());
        verify(embeddings, never()).embed(any());
        verify(vectors, never()).search(any(), any(), anyInt());
    }

    @Test
    void vectorModeDoesNotCallMysqlExactOrKeywordChannels() {
        KnowledgeSearchMapper mapper = mock(KnowledgeSearchMapper.class);
        EmbeddingGateway embeddings = mock(EmbeddingGateway.class);
        KnowledgeVectorStore vectors = mock(KnowledgeVectorStore.class);
        SearchRow vector = row("chunk-vector", "向量召回", 0D);
        when(embeddings.embed(any())).thenReturn(
                List.of(new float[]{0.1F, 0.2F}));
        when(vectors.search(any(), any(), anyInt())).thenReturn(
                List.of(new KnowledgeVectorStore.VectorMatch(
                        "chunk-vector", 0.91D, vector.content(), Map.of()
                ))
        );
        when(mapper.activeByIds(any(), any())).thenReturn(List.of(vector));
        KnowledgeHybridRetrievalService service =
                new KnowledgeHybridRetrievalService(
                        mapper, embeddings, vectors, executor);

        var result = service.retrieve(
                plan(),
                List.of(1L),
                5,
                EnumSet.of(KnowledgeHybridRetrievalService.Channel.VECTOR)
        );

        assertThat(result.chunks())
                .extracting(chunk -> chunk.hit().chunkId())
                .containsExactly("chunk-vector");
        assertThat(result.channels())
                .extracting(KnowledgeSearchViews.ChannelTrace::channel)
                .containsExactly("VECTOR");
        verify(mapper, never()).exact(anyString(), any(), anyInt());
        verify(mapper, never()).keyword(anyString(), any(), anyInt());
    }

    private KnowledgeQueryPlan plan() {
        return new KnowledgeQueryPlan(
                "职位发布规范",
                "职位发布规范",
                List.of("职位发布规范"),
                List.of("职位", "规范"),
                false,
                "无需补全"
        );
    }

    private SearchRow row(String id, String content, double score) {
        return new SearchRow(
                id,
                1L,
                2L,
                3L,
                0,
                content,
                "guide.md",
                "https://example.test/guide",
                "career",
                score
        );
    }
}
