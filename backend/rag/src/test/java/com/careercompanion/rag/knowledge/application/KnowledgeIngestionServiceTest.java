package com.careercompanion.rag.knowledge.application;

import com.careercompanion.rag.knowledge.ingestion.DocumentChunker;
import com.careercompanion.rag.knowledge.ingestion.DocumentParser;
import com.careercompanion.rag.knowledge.ingestion.KnowledgeDocumentStorage;
import com.careercompanion.rag.knowledge.ingestion.KnowledgeIngestionException;
import com.careercompanion.rag.knowledge.ingestion.TikaDocumentParser;
import com.careercompanion.rag.knowledge.persistence.KnowledgeMapper;
import com.careercompanion.rag.knowledge.vector.EmbeddingGateway;
import com.careercompanion.rag.knowledge.vector.KnowledgeVectorStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KnowledgeIngestionServiceTest {

    private static final Instant NOW = Instant.parse("2026-07-29T12:00:00Z");

    @TempDir
    Path temporaryDirectory;

    @Test
    void createsKnowledgeBaseWithTheSelectedVisibility() {
        KnowledgeMapper mapper = mock(KnowledgeMapper.class);
        KnowledgeVectorStore vectorStore = mock(KnowledgeVectorStore.class);
        EmbeddingGateway embeddings = mock(EmbeddingGateway.class);
        doAnswer(invocation -> {
            KnowledgeMapper.BaseWrite write = invocation.getArgument(0);
            write.setId(9L);
            return 1;
        }).when(mapper).insertBase(any());
        when(mapper.findBase(9L)).thenReturn(new KnowledgeMapper.BaseRow(
                9L,
                "企业招聘规范",
                "企业用户可见",
                "chunks",
                KnowledgeBaseVisibility.ENTERPRISE,
                true,
                NOW,
                NOW
        ));
        KnowledgeIngestionService service = service(
                mapper, embeddings, vectorStore);

        KnowledgeViews.Base created = service.createBase(
                1L,
                "企业招聘规范",
                "企业用户可见",
                KnowledgeBaseVisibility.ENTERPRISE
        );

        ArgumentCaptor<KnowledgeMapper.BaseWrite> write =
                ArgumentCaptor.forClass(KnowledgeMapper.BaseWrite.class);
        verify(mapper).insertBase(write.capture());
        assertThat(write.getValue().getVisibility())
                .isEqualTo(KnowledgeBaseVisibility.ENTERPRISE);
        assertThat(created.visibility())
                .isEqualTo(KnowledgeBaseVisibility.ENTERPRISE);
    }

    @Test
    void failedUpdateKeepsPreviousVersionActiveAndRecordsFailure() {
        KnowledgeMapper mapper = mock(KnowledgeMapper.class);
        KnowledgeVectorStore vectorStore = mock(KnowledgeVectorStore.class);
        EmbeddingGateway embeddings = mock(EmbeddingGateway.class);
        KnowledgeMapper.BaseRow base = new KnowledgeMapper.BaseRow(
                1L,
                "Career",
                null,
                "chunks",
                KnowledgeBaseVisibility.AUTHENTICATED,
                true,
                NOW,
                NOW
        );
        KnowledgeMapper.DocumentRow document =
                new KnowledgeMapper.DocumentRow(
                        2L, 1L, "guide.md", "https://example.test/guide",
                        5L, "INDEXED", "old-hash", NOW, NOW);
        when(mapper.findBase(1L)).thenReturn(base);
        when(mapper.findDocument(1L, 2L)).thenReturn(document);
        when(mapper.lockDocumentForUpdate(1L, 2L)).thenReturn(document);
        when(mapper.findDocumentById(2L)).thenReturn(document);
        when(mapper.maxVersion(2L)).thenReturn(1);
        doAnswer(invocation -> {
            KnowledgeMapper.VersionWrite write = invocation.getArgument(0);
            write.setId(6L);
            return 1;
        }).when(mapper).insertVersion(any());
        when(embeddings.embed(any())).thenThrow(
                KnowledgeIngestionException.providerFailed(
                        new IllegalStateException("provider down")));
        KnowledgeIngestionService service = service(
                mapper, embeddings, vectorStore);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "guide.md",
                "text/markdown",
                "# changed\nnew content".getBytes()
        );

        KnowledgeViews.Task task =
                service.updateDocument(1L, 2L, file);

        assertThat(task.status()).isEqualTo("RUNNING");
        verify(mapper).failVersion(
                org.mockito.ArgumentMatchers.eq(6L),
                org.mockito.ArgumentMatchers.eq(
                        "KNOWLEDGE_INDEX_PROVIDER_FAILED"),
                any()
        );
        verify(mapper).restoreDocumentAfterFailure(2L, NOW);
        verify(mapper).disableVersionChunks(6L);
        verify(mapper).enableVersionChunks(5L);
        verify(mapper, never()).activateDocumentVersion(
                anyLong(), anyLong(), any(), any());
    }

    @Test
    void recordsTheSpecificParserSafetyErrorOnTheTaskAndVersion() {
        KnowledgeMapper mapper = mock(KnowledgeMapper.class);
        KnowledgeVectorStore vectorStore = mock(KnowledgeVectorStore.class);
        EmbeddingGateway embeddings = mock(EmbeddingGateway.class);
        DocumentParser parser = mock(DocumentParser.class);
        KnowledgeMapper.BaseRow base = new KnowledgeMapper.BaseRow(
                1L,
                "Career",
                null,
                "chunks",
                KnowledgeBaseVisibility.AUTHENTICATED,
                true,
                NOW,
                NOW
        );
        KnowledgeMapper.DocumentRow document =
                new KnowledgeMapper.DocumentRow(
                        2L, 1L, "guide.md", null,
                        5L, "INDEXED", "old-hash", NOW, NOW);
        when(mapper.findBase(1L)).thenReturn(base);
        when(mapper.findDocument(1L, 2L)).thenReturn(document);
        when(mapper.lockDocumentForUpdate(1L, 2L)).thenReturn(document);
        when(mapper.findDocumentById(2L)).thenReturn(document);
        when(mapper.maxVersion(2L)).thenReturn(1);
        doAnswer(invocation -> {
            KnowledgeMapper.VersionWrite write = invocation.getArgument(0);
            write.setId(6L);
            return 1;
        }).when(mapper).insertVersion(any());
        when(parser.parse(any(), any(), any())).thenThrow(
                KnowledgeIngestionException.textLimitExceeded(
                        new IllegalStateException("limit"))
        );
        KnowledgeIngestionService service = new KnowledgeIngestionService(
                mapper,
                parser,
                new DocumentChunker(300, 30),
                new KnowledgeDocumentStorage(temporaryDirectory.toString()),
                embeddings,
                vectorStore,
                new ObjectMapper(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                "chunks"
        );
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "guide.md",
                "text/markdown",
                "# changed\nnew content".getBytes()
        );

        KnowledgeViews.Task task =
                service.updateDocument(1L, 2L, file);
        assertThat(task.status()).isEqualTo("RUNNING");
        verify(mapper).failVersion(
                6L,
                "KNOWLEDGE_DOCUMENT_TEXT_LIMIT_EXCEEDED",
                "limit"
        );
        verify(mapper).failTask(
                any(),
                org.mockito.ArgumentMatchers.eq(
                        "KNOWLEDGE_DOCUMENT_TEXT_LIMIT_EXCEEDED"),
                org.mockito.ArgumentMatchers.eq("limit"),
                org.mockito.ArgumentMatchers.eq(NOW)
        );
    }

    @Test
    void returnsRunningTaskBeforeTheBackgroundIndexerStarts() {
        KnowledgeMapper mapper = mock(KnowledgeMapper.class);
        KnowledgeVectorStore vectorStore = mock(KnowledgeVectorStore.class);
        EmbeddingGateway embeddings = mock(EmbeddingGateway.class);
        KnowledgeMapper.BaseRow base = new KnowledgeMapper.BaseRow(
                1L,
                "Career",
                null,
                "chunks",
                KnowledgeBaseVisibility.AUTHENTICATED,
                true,
                NOW,
                NOW
        );
        KnowledgeMapper.DocumentRow document =
                new KnowledgeMapper.DocumentRow(
                        2L, 1L, "guide.md", null,
                        5L, "INDEXED", "old-hash", NOW, NOW);
        when(mapper.findBase(1L)).thenReturn(base);
        when(mapper.findDocument(1L, 2L)).thenReturn(document);
        when(mapper.lockDocumentForUpdate(1L, 2L)).thenReturn(document);
        when(mapper.findDocumentById(2L)).thenReturn(document);
        when(mapper.maxVersion(2L)).thenReturn(1);
        doAnswer(invocation -> {
            KnowledgeMapper.VersionWrite write = invocation.getArgument(0);
            write.setId(6L);
            return 1;
        }).when(mapper).insertVersion(any());
        when(mapper.findTask(any())).thenAnswer(invocation ->
                new KnowledgeMapper.TaskRow(
                        invocation.getArgument(0),
                        1L,
                        2L,
                        6L,
                        "UPDATE",
                        "RUNNING",
                        null,
                        null,
                        NOW,
                        null
                ));
        when(embeddings.embed(any())).thenReturn(
                List.of(new float[]{0.1F, 0.2F}));
        AtomicReference<Runnable> queued = new AtomicReference<>();
        KnowledgeIngestionService service = new KnowledgeIngestionService(
                mapper,
                new TikaDocumentParser(),
                new DocumentChunker(300, 30),
                new KnowledgeDocumentStorage(temporaryDirectory.toString()),
                embeddings,
                vectorStore,
                new ObjectMapper(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                "chunks",
                queued::set
        );
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "guide.md",
                "text/markdown",
                "# changed\nnew content".getBytes()
        );

        KnowledgeViews.Task task =
                service.updateDocument(1L, 2L, file);

        assertThat(task.status()).isEqualTo("RUNNING");
        assertThat(queued.get()).isNotNull();
        verifyNoInteractions(embeddings);
        queued.get().run();
        verify(embeddings).embed(any());
    }

    private KnowledgeIngestionService service(
            KnowledgeMapper mapper,
            EmbeddingGateway embeddings,
            KnowledgeVectorStore vectorStore
    ) {
        return new KnowledgeIngestionService(
                mapper,
                new TikaDocumentParser(),
                new DocumentChunker(300, 30),
                new KnowledgeDocumentStorage(
                        temporaryDirectory.toString()),
                embeddings,
                vectorStore,
                new ObjectMapper(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                "chunks"
        );
    }
}
