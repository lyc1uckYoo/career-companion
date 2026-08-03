package com.careercompanion.rag.knowledge.application;

import com.careercompanion.rag.knowledge.ingestion.KnowledgeIngestionException;
import com.careercompanion.rag.knowledge.persistence.KnowledgeMapper;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeIngestionPreparationServiceTest {

    @Test
    void rejectsConcurrentVersionCreationWhileDocumentIsProcessing() {
        KnowledgeMapper mapper = mock(KnowledgeMapper.class);
        Instant now = Instant.parse("2026-07-29T12:00:00Z");
        when(mapper.lockDocumentForUpdate(1L, 2L)).thenReturn(
                new KnowledgeMapper.DocumentRow(
                        2L,
                        1L,
                        "guide.md",
                        null,
                        5L,
                        "PROCESSING",
                        "old-hash",
                        now,
                        now
                )
        );
        KnowledgeIngestionPreparationService service =
                new KnowledgeIngestionPreparationService(
                        mapper,
                        Clock.fixed(now, ZoneOffset.UTC)
                );

        assertThatThrownBy(() -> service.prepare(
                1L,
                2L,
                "stored.md",
                "guide.md",
                "text/markdown",
                128L,
                "new-hash",
                "UPDATE"
        )).isInstanceOfSatisfying(
                KnowledgeIngestionException.class,
                exception -> org.assertj.core.api.Assertions.assertThat(
                        exception.code()
                ).isEqualTo("KNOWLEDGE_DOCUMENT_BUSY")
        );
        verify(mapper, never()).maxVersion(2L);
    }
}
