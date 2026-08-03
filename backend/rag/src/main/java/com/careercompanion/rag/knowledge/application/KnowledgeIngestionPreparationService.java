package com.careercompanion.rag.knowledge.application;

import com.careercompanion.rag.knowledge.ingestion.KnowledgeIngestionException;
import com.careercompanion.rag.knowledge.persistence.KnowledgeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@Profile("identity")
public class KnowledgeIngestionPreparationService {

    private final KnowledgeMapper mapper;
    private final Clock clock;

    @Autowired
    public KnowledgeIngestionPreparationService(KnowledgeMapper mapper) {
        this(mapper, Clock.systemUTC());
    }

    KnowledgeIngestionPreparationService(
            KnowledgeMapper mapper,
            Clock clock
    ) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public PreparedTask prepare(
            long baseId,
            long documentId,
            String storageName,
            String originalName,
            String mediaType,
            long sizeBytes,
            String contentHash,
            String operation
    ) {
        KnowledgeMapper.DocumentRow document =
                mapper.lockDocumentForUpdate(baseId, documentId);
        if (document == null) {
            throw KnowledgeIngestionException.notFound();
        }
        if ("PROCESSING".equals(document.status())) {
            throw KnowledgeIngestionException.busy();
        }
        KnowledgeMapper.VersionWrite version = new KnowledgeMapper.VersionWrite(
                documentId,
                mapper.maxVersion(documentId) + 1,
                storageName,
                originalName,
                mediaType,
                sizeBytes,
                contentHash
        );
        mapper.insertVersion(version);
        String taskId = UUID.randomUUID().toString();
        Instant started = clock.instant();
        mapper.insertTask(new KnowledgeMapper.TaskWrite(
                taskId,
                baseId,
                documentId,
                version.getId(),
                operation,
                started
        ));
        mapper.markDocumentProcessing(documentId, started);
        mapper.markVersionProcessing(version.getId());
        return new PreparedTask(
                taskId,
                baseId,
                documentId,
                version.getId(),
                operation,
                started
        );
    }

    public record PreparedTask(
            String taskId,
            long baseId,
            long documentId,
            long versionId,
            String operation,
            Instant startedAt
    ) {
    }
}
