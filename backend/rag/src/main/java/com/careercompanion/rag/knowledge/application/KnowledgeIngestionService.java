package com.careercompanion.rag.knowledge.application;

import com.careercompanion.rag.knowledge.ingestion.DocumentChunker;
import com.careercompanion.rag.knowledge.ingestion.DocumentParser;
import com.careercompanion.rag.knowledge.ingestion.KnowledgeDocumentStorage;
import com.careercompanion.rag.knowledge.ingestion.KnowledgeIngestionException;
import com.careercompanion.rag.knowledge.persistence.KnowledgeMapper;
import com.careercompanion.rag.knowledge.vector.EmbeddingGateway;
import com.careercompanion.rag.knowledge.vector.KnowledgeVectorStore;
import com.careercompanion.rag.knowledge.vector.KnowledgeVectorStore.VectorRecord;
import com.careercompanion.rag.knowledge.application.KnowledgeIngestionPreparationService.PreparedTask;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Service
@Profile("identity")
public class KnowledgeIngestionService {

    private static final long MAX_BYTES = 20L * 1024L * 1024L;
    private static final int EMBEDDING_BATCH_SIZE = 10;

    private final KnowledgeMapper mapper;
    private final KnowledgeIngestionPreparationService preparationService;
    private final DocumentParser parser;
    private final DocumentChunker chunker;
    private final KnowledgeDocumentStorage storage;
    private final EmbeddingGateway embeddings;
    private final KnowledgeVectorStore vectorStore;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String collectionName;
    private final Executor ingestionExecutor;

    @Autowired
    public KnowledgeIngestionService(
            KnowledgeMapper mapper,
            KnowledgeIngestionPreparationService preparationService,
            DocumentParser parser,
            DocumentChunker chunker,
            KnowledgeDocumentStorage storage,
            EmbeddingGateway embeddings,
            KnowledgeVectorStore vectorStore,
            ObjectMapper objectMapper,
            @Qualifier("knowledgeIngestionExecutor")
            Executor ingestionExecutor,
            @Value("${career-companion.rag.milvus.collection:career_knowledge_chunks}")
            String collectionName
    ) {
        this(
                mapper,
                preparationService,
                parser,
                chunker,
                storage,
                embeddings,
                vectorStore,
                objectMapper,
                Clock.systemUTC(),
                collectionName,
                ingestionExecutor
        );
    }

    KnowledgeIngestionService(
            KnowledgeMapper mapper,
            DocumentParser parser,
            DocumentChunker chunker,
            KnowledgeDocumentStorage storage,
            EmbeddingGateway embeddings,
            KnowledgeVectorStore vectorStore,
            ObjectMapper objectMapper,
            Clock clock,
            String collectionName
    ) {
        this(
                mapper,
                parser,
                chunker,
                storage,
                embeddings,
                vectorStore,
                objectMapper,
                clock,
                collectionName,
                Runnable::run
        );
    }

    KnowledgeIngestionService(
            KnowledgeMapper mapper,
            DocumentParser parser,
            DocumentChunker chunker,
            KnowledgeDocumentStorage storage,
            EmbeddingGateway embeddings,
            KnowledgeVectorStore vectorStore,
            ObjectMapper objectMapper,
            Clock clock,
            String collectionName,
            Executor ingestionExecutor
    ) {
        this(
                mapper,
                new KnowledgeIngestionPreparationService(mapper, clock),
                parser,
                chunker,
                storage,
                embeddings,
                vectorStore,
                objectMapper,
                clock,
                collectionName,
                ingestionExecutor
        );
    }

    private KnowledgeIngestionService(
            KnowledgeMapper mapper,
            KnowledgeIngestionPreparationService preparationService,
            DocumentParser parser,
            DocumentChunker chunker,
            KnowledgeDocumentStorage storage,
            EmbeddingGateway embeddings,
            KnowledgeVectorStore vectorStore,
            ObjectMapper objectMapper,
            Clock clock,
            String collectionName,
            Executor ingestionExecutor
    ) {
        this.mapper = mapper;
        this.preparationService = preparationService;
        this.parser = parser;
        this.chunker = chunker;
        this.storage = storage;
        this.embeddings = embeddings;
        this.vectorStore = vectorStore;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.collectionName = collectionName;
        this.ingestionExecutor = ingestionExecutor;
    }

    public KnowledgeViews.Base createBase(
            long actorId,
            String nameValue,
            String descriptionValue,
            KnowledgeBaseVisibility visibility
    ) {
        String name = required(nameValue, 120);
        String description = optional(descriptionValue, 500);
        KnowledgeMapper.BaseWrite write =
                new KnowledgeMapper.BaseWrite(
                        name,
                        description,
                        collectionName,
                        visibility == null
                                ? KnowledgeBaseVisibility.AUTHENTICATED
                                : visibility,
                        actorId
                );
        mapper.insertBase(write);
        return base(mapper.findBase(write.getId()));
    }

    public List<KnowledgeViews.Base> bases() {
        return mapper.findBases().stream().map(this::base).toList();
    }

    public KnowledgeViews.BaseDetail baseDetail(long baseId) {
        KnowledgeMapper.BaseRow row = requireBase(baseId);
        return new KnowledgeViews.BaseDetail(
                base(row),
                mapper.findDocuments(baseId).stream()
                        .map(this::document)
                        .toList()
        );
    }

    public KnowledgeViews.Task addDocument(
            long actorId,
            long baseId,
            String sourceUrl,
            MultipartFile file
    ) {
        requireBase(baseId);
        Upload upload = upload(file);
        KnowledgeMapper.DocumentWrite document =
                new KnowledgeMapper.DocumentWrite(
                        baseId,
                        upload.originalName(),
                        optional(sourceUrl, 1000),
                        actorId
                );
        mapper.insertDocument(document);
        return createAndIndex(
                baseId,
                document.getId(),
                upload,
                "ADD"
        );
    }

    public KnowledgeViews.Task updateDocument(
            long baseId,
            long documentId,
            MultipartFile file
    ) {
        KnowledgeMapper.DocumentRow document =
                requireDocument(baseId, documentId);
        Upload upload = upload(file);
        if (upload.contentHash().equals(document.contentHash())) {
            throw KnowledgeIngestionException.duplicate();
        }
        return createAndIndex(baseId, documentId, upload, "UPDATE");
    }

    public KnowledgeViews.Task reindex(long baseId, long documentId) {
        KnowledgeMapper.DocumentRow document =
                requireDocument(baseId, documentId);
        if (document.currentVersionId() == null) {
            throw KnowledgeIngestionException.notFound();
        }
        KnowledgeMapper.VersionRow current =
                mapper.findVersion(document.currentVersionId());
        byte[] content = storage.load(current.storageName());
        Upload upload = new Upload(
                content,
                current.originalName(),
                current.mediaType(),
                current.contentHash()
        );
        return createAndIndex(baseId, documentId, upload, "REINDEX");
    }

    public void deleteDocument(long baseId, long documentId) {
        requireDocument(baseId, documentId);
        List<String> storageNames = mapper.findStorageNames(documentId);
        if (mapper.deleteDocument(baseId, documentId) != 1) {
            throw KnowledgeIngestionException.busy();
        }
        try {
            vectorStore.ensureCollection();
            vectorStore.deleteDocument(documentId);
        }
        catch (RuntimeException ignored) {
            // MySQL deletion is the retrieval truth. Stale vectors are inert.
        }
        storageNames.forEach(storage::delete);
    }

    public KnowledgeViews.Task task(String taskId) {
        KnowledgeMapper.TaskRow row = mapper.findTask(taskId);
        if (row == null) {
            throw KnowledgeIngestionException.notFound();
        }
        return task(row);
    }

    public List<KnowledgeViews.AclEntry> acl(long baseId) {
        requireBase(baseId);
        return mapper.findAcl(baseId).stream()
                .map(row -> new KnowledgeViews.AclEntry(
                        row.subjectType(), row.subjectId()))
                .toList();
    }

    @Transactional
    public List<KnowledgeViews.AclEntry> replaceAcl(
            long actorId,
            long baseId,
            List<KnowledgeViews.AclEntry> entries
    ) {
        requireBase(baseId);
        mapper.deleteAcl(baseId);
        if (entries != null) {
            entries.stream()
                    .distinct()
                    .limit(200)
                    .forEach(entry -> {
                        if (entry.subjectId() <= 0
                                || (!"USER".equals(entry.subjectType())
                                && !"ENTERPRISE".equals(
                                        entry.subjectType()))) {
                            throw KnowledgeIngestionException
                                    .unsupportedDocument();
                        }
                        mapper.insertAcl(new KnowledgeMapper.AclWrite(
                                baseId,
                                entry.subjectType(),
                                entry.subjectId(),
                                actorId
                        ));
                    });
        }
        return acl(baseId);
    }

    private KnowledgeViews.Task createAndIndex(
            long baseId,
            long documentId,
            Upload upload,
            String operation
    ) {
        KnowledgeDocumentStorage.StoredDocument stored =
                storage.store(upload.content(), upload.originalName());
        PreparedTask prepared = preparationService.prepare(
                baseId,
                documentId,
                stored.storageName(),
                upload.originalName(),
                upload.mediaType(),
                upload.content().length,
                upload.contentHash(),
                operation
        );
        KnowledgeViews.Task snapshot = new KnowledgeViews.Task(
                prepared.taskId(),
                prepared.baseId(),
                prepared.documentId(),
                prepared.versionId(),
                prepared.operation(),
                "RUNNING",
                null,
                null,
                prepared.startedAt(),
                null
        );
        try {
            ingestionExecutor.execute(() -> {
                try {
                    index(
                            prepared.taskId(),
                            prepared.baseId(),
                            prepared.documentId(),
                            prepared.versionId(),
                            upload
                    );
                }
                catch (RuntimeException exception) {
                    fail(
                            prepared.taskId(),
                            prepared.documentId(),
                            prepared.versionId(),
                            exception
                    );
                }
            });
        }
        catch (RejectedExecutionException exception) {
            fail(
                    prepared.taskId(),
                    prepared.documentId(),
                    prepared.versionId(),
                    KnowledgeIngestionException.providerFailed(exception)
            );
            throw KnowledgeIngestionException.providerFailed(exception);
        }
        return snapshot;
    }

    private void index(
            String taskId,
            long baseId,
            long documentId,
            long versionId,
            Upload upload
    ) {
        DocumentParser.ParsedDocument parsed = parser.parse(
                upload.content(),
                upload.originalName(),
                upload.mediaType()
        );
        List<String> chunks = chunker.chunk(parsed.text());
        if (chunks.isEmpty()) {
            throw KnowledgeIngestionException.emptyDocument();
        }
        KnowledgeMapper.DocumentRow document =
                requireDocument(baseId, documentId);
        KnowledgeMapper.BaseRow base = requireBase(baseId);
        List<VectorRecord> records = new ArrayList<>(chunks.size());
        for (int offset = 0; offset < chunks.size();
             offset += EMBEDDING_BATCH_SIZE) {
            int end = Math.min(chunks.size(), offset + EMBEDDING_BATCH_SIZE);
            List<String> batch = chunks.subList(offset, end);
            List<float[]> vectors = embeddings.embed(batch);
            if (vectors.size() != batch.size()) {
                throw KnowledgeIngestionException.providerFailed(
                        new IllegalStateException("Embedding count mismatch")
                );
            }
            for (int index = offset; index < end; index++) {
                String chunkId = UUID.randomUUID().toString();
                String content = chunks.get(index);
                String contentHash = sha256(
                        content.getBytes(StandardCharsets.UTF_8));
                Map<String, Object> metadata = metadata(
                        base, document, versionId, index, contentHash);
                mapper.insertChunk(new KnowledgeMapper.ChunkWrite(
                        chunkId, baseId, documentId, versionId, index,
                        content, contentHash, json(metadata)
                ));
                records.add(new VectorRecord(
                        chunkId,
                        vectors.get(index - offset),
                        content,
                        metadata
                ));
            }
        }
        vectorStore.ensureCollection();
        vectorStore.upsert(records);
        Long previousVersionId = document.currentVersionId();
        Instant now = clock.instant();
        mapper.disableDocumentChunks(documentId);
        mapper.enableVersionChunks(versionId);
        mapper.completeVersion(
                versionId,
                parsed.parserName(),
                parsed.text().length(),
                chunks.size(),
                now
        );
        mapper.activateDocumentVersion(
                documentId, versionId, upload.contentHash(), now);
        mapper.completeTask(taskId, now);
        if (previousVersionId != null
                && previousVersionId.longValue() != versionId) {
            try {
                vectorStore.deleteVersion(previousVersionId);
            }
            catch (RuntimeException ignored) {
                // Old rows are excluded by the current-version MySQL truth and
                // can be removed by the next reindex/delete maintenance pass.
            }
        }
    }

    private void fail(
            String taskId,
            long documentId,
            long versionId,
            RuntimeException exception
    ) {
        Instant now = clock.instant();
        Throwable root = exception;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage() == null
                ? root.getClass().getSimpleName()
                : root.getMessage();
        if (message.length() > 1000) {
            message = message.substring(0, 1000);
        }
        String code = exception instanceof KnowledgeIngestionException ingestion
                ? ingestion.code()
                : "UNEXPECTED_INGESTION_FAILURE";
        mapper.failVersion(versionId, code, message);
        mapper.failTask(taskId, code, message, now);
        mapper.restoreDocumentAfterFailure(documentId, now);
        mapper.disableVersionChunks(versionId);
        KnowledgeMapper.DocumentRow current =
                mapper.findDocumentById(documentId);
        if (current != null && current.currentVersionId() != null
                && current.currentVersionId().longValue() != versionId) {
            mapper.enableVersionChunks(current.currentVersionId());
        }
        try {
            vectorStore.deleteVersion(versionId);
        }
        catch (RuntimeException ignored) {
            // MySQL remains the retrieval truth; failed versions stay disabled.
        }
    }

    private Upload upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw KnowledgeIngestionException.unsupportedDocument();
        }
        if (file.getSize() > MAX_BYTES) {
            throw KnowledgeIngestionException.unsupportedDocument();
        }
        try {
            byte[] content = file.getBytes();
            String name = file.getOriginalFilename();
            if (name == null || name.isBlank() || name.length() > 255) {
                throw KnowledgeIngestionException.unsupportedDocument();
            }
            String mediaType = file.getContentType();
            return new Upload(
                    content,
                    name.trim(),
                    mediaType == null ? "application/octet-stream" : mediaType,
                    sha256(content)
            );
        }
        catch (IOException exception) {
            throw KnowledgeIngestionException.storageFailed(exception);
        }
    }

    private Map<String, Object> metadata(
            KnowledgeMapper.BaseRow base,
            KnowledgeMapper.DocumentRow document,
            long versionId,
            int index,
            String contentHash
    ) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("knowledgeBaseId", base.id());
        metadata.put("knowledgeBaseName", base.name());
        metadata.put("documentId", document.id());
        metadata.put("documentVersionId", versionId);
        metadata.put("documentName", document.name());
        metadata.put("sourceUrl", document.sourceUrl() == null
                ? "" : document.sourceUrl());
        metadata.put("chunkIndex", index);
        metadata.put("contentHash", contentHash);
        return metadata;
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        }
        catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(content));
        }
        catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private KnowledgeMapper.BaseRow requireBase(long baseId) {
        KnowledgeMapper.BaseRow row = mapper.findBase(baseId);
        if (row == null) {
            throw KnowledgeIngestionException.notFound();
        }
        return row;
    }

    private KnowledgeMapper.DocumentRow requireDocument(
            long baseId,
            long documentId
    ) {
        KnowledgeMapper.DocumentRow row =
                mapper.findDocument(baseId, documentId);
        if (row == null) {
            throw KnowledgeIngestionException.notFound();
        }
        return row;
    }

    private KnowledgeViews.Base base(KnowledgeMapper.BaseRow row) {
        return new KnowledgeViews.Base(
                row.id(), row.name(), row.description(), row.collectionName(),
                row.visibility(),
                row.createdAt(), row.updatedAt()
        );
    }

    private KnowledgeViews.Document document(KnowledgeMapper.DocumentRow row) {
        return new KnowledgeViews.Document(
                row.id(), row.knowledgeBaseId(), row.name(), row.sourceUrl(),
                row.currentVersionId(), row.status(),
                row.createdAt(), row.updatedAt()
        );
    }

    private KnowledgeViews.Task task(KnowledgeMapper.TaskRow row) {
        return new KnowledgeViews.Task(
                row.id(), row.knowledgeBaseId(), row.documentId(),
                row.documentVersionId(), row.operationType(), row.status(),
                row.errorCode(), row.errorMessage(),
                row.startedAt(), row.completedAt()
        );
    }

    private String required(String value, int max) {
        String normalized = optional(value, max);
        if (normalized == null || normalized.isBlank()) {
            throw KnowledgeIngestionException.unsupportedDocument();
        }
        return normalized;
    }

    private String optional(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.codePointCount(0, normalized.length()) > max) {
            throw KnowledgeIngestionException.unsupportedDocument();
        }
        return normalized;
    }

    private record Upload(
            byte[] content,
            String originalName,
            String mediaType,
            String contentHash
    ) {
    }
}
