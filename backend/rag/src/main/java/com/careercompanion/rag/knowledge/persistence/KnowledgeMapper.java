package com.careercompanion.rag.knowledge.persistence;

import com.careercompanion.rag.knowledge.application.KnowledgeBaseVisibility;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface KnowledgeMapper {

    @Insert("""
            INSERT INTO knowledge_base (
                name, description, collection_name, visibility, created_by
            ) VALUES (
                #{name}, #{description}, #{collectionName},
                #{visibility}, #{createdBy}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertBase(BaseWrite write);

    @Select("""
            SELECT id, name, description, collection_name, visibility, enabled,
                   created_at, updated_at
            FROM knowledge_base
            WHERE enabled = 1
            ORDER BY id DESC
            """)
    List<BaseRow> findBases();

    @Select("""
            SELECT id, name, description, collection_name, visibility, enabled,
                   created_at, updated_at
            FROM knowledge_base
            WHERE id = #{id} AND enabled = 1
            """)
    BaseRow findBase(long id);

    @Insert("""
            INSERT INTO knowledge_document (
                knowledge_base_id, name, source_url, status, created_by
            ) VALUES (
                #{knowledgeBaseId}, #{name}, #{sourceUrl},
                'UPLOADED', #{createdBy}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertDocument(DocumentWrite write);

    @Select("""
            SELECT id, knowledge_base_id, name, source_url,
                   current_version_id, status, content_hash,
                   created_at, updated_at
            FROM knowledge_document
            WHERE id = #{documentId}
              AND knowledge_base_id = #{knowledgeBaseId}
            """)
    DocumentRow findDocument(
            @Param("knowledgeBaseId") long knowledgeBaseId,
            @Param("documentId") long documentId
    );

    @Select("""
            SELECT id, knowledge_base_id, name, source_url,
                   current_version_id, status, content_hash,
                   created_at, updated_at
            FROM knowledge_document
            WHERE id = #{documentId}
              AND knowledge_base_id = #{knowledgeBaseId}
            FOR UPDATE
            """)
    DocumentRow lockDocumentForUpdate(
            @Param("knowledgeBaseId") long knowledgeBaseId,
            @Param("documentId") long documentId
    );

    @Select("""
            SELECT id, knowledge_base_id, name, source_url,
                   current_version_id, status, content_hash,
                   created_at, updated_at
            FROM knowledge_document
            WHERE id = #{documentId}
            """)
    DocumentRow findDocumentById(long documentId);

    @Select("""
            SELECT id, knowledge_base_id, name, source_url,
                   current_version_id, status, content_hash,
                   created_at, updated_at
            FROM knowledge_document
            WHERE knowledge_base_id = #{knowledgeBaseId}
            ORDER BY id DESC
            """)
    List<DocumentRow> findDocuments(long knowledgeBaseId);

    @Select("""
            SELECT COALESCE(MAX(version_no), 0)
            FROM knowledge_document_version
            WHERE document_id = #{documentId}
            """)
    int maxVersion(long documentId);

    @Insert("""
            INSERT INTO knowledge_document_version (
                document_id, version_no, storage_name, original_name,
                media_type, size_bytes, content_hash, status
            ) VALUES (
                #{documentId}, #{versionNo}, #{storageName}, #{originalName},
                #{mediaType}, #{sizeBytes}, #{contentHash}, 'UPLOADED'
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertVersion(VersionWrite write);

    @Select("""
            SELECT id, document_id, version_no, storage_name, original_name,
                   media_type, size_bytes, content_hash, parser_name,
                   character_count, chunk_count, status,
                   error_code, error_message, created_at, indexed_at
            FROM knowledge_document_version
            WHERE id = #{versionId}
            """)
    VersionRow findVersion(long versionId);

    @Update("""
            UPDATE knowledge_document
            SET status = 'PROCESSING', updated_at = #{now}
            WHERE id = #{documentId}
            """)
    int markDocumentProcessing(
            @Param("documentId") long documentId,
            @Param("now") Instant now
    );

    @Update("""
            UPDATE knowledge_document_version
            SET status = 'PROCESSING'
            WHERE id = #{versionId} AND status = 'UPLOADED'
            """)
    int markVersionProcessing(long versionId);

    @Insert("""
            INSERT INTO knowledge_ingestion_task (
                id, knowledge_base_id, document_id, document_version_id,
                operation_type, status, started_at
            ) VALUES (
                #{id}, #{knowledgeBaseId}, #{documentId}, #{documentVersionId},
                #{operationType}, 'RUNNING', #{startedAt}
            )
            """)
    int insertTask(TaskWrite write);

    @Insert("""
            INSERT INTO knowledge_document_chunk (
                id, knowledge_base_id, document_id, document_version_id,
                chunk_index, content, content_hash, metadata_json, enabled
            ) VALUES (
                #{id}, #{knowledgeBaseId}, #{documentId}, #{documentVersionId},
                #{chunkIndex}, #{content}, #{contentHash},
                CAST(#{metadataJson} AS JSON), 0
            )
            """)
    int insertChunk(ChunkWrite write);

    @Update("""
            UPDATE knowledge_document_chunk
            SET enabled = 0
            WHERE document_id = #{documentId} AND enabled = 1
            """)
    int disableDocumentChunks(long documentId);

    @Update("""
            UPDATE knowledge_document_chunk
            SET enabled = 1
            WHERE document_version_id = #{versionId}
            """)
    int enableVersionChunks(long versionId);

    @Update("""
            UPDATE knowledge_document_chunk
            SET enabled = 0
            WHERE document_version_id = #{versionId}
            """)
    int disableVersionChunks(long versionId);

    @Update("""
            UPDATE knowledge_document_version
            SET status = 'INDEXED', parser_name = #{parserName},
                character_count = #{characterCount},
                chunk_count = #{chunkCount}, indexed_at = #{now},
                error_code = NULL, error_message = NULL
            WHERE id = #{versionId}
            """)
    int completeVersion(
            @Param("versionId") long versionId,
            @Param("parserName") String parserName,
            @Param("characterCount") int characterCount,
            @Param("chunkCount") int chunkCount,
            @Param("now") Instant now
    );

    @Update("""
            UPDATE knowledge_document
            SET current_version_id = #{versionId},
                content_hash = #{contentHash},
                status = 'INDEXED', updated_at = #{now}
            WHERE id = #{documentId}
            """)
    int activateDocumentVersion(
            @Param("documentId") long documentId,
            @Param("versionId") long versionId,
            @Param("contentHash") String contentHash,
            @Param("now") Instant now
    );

    @Update("""
            UPDATE knowledge_ingestion_task
            SET status = 'SUCCEEDED', completed_at = #{now}
            WHERE id = #{taskId} AND status = 'RUNNING'
            """)
    int completeTask(
            @Param("taskId") String taskId,
            @Param("now") Instant now
    );

    @Update("""
            UPDATE knowledge_document_version
            SET status = 'FAILED', error_code = #{errorCode},
                error_message = #{errorMessage}
            WHERE id = #{versionId}
            """)
    int failVersion(
            @Param("versionId") long versionId,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage
    );

    @Update("""
            UPDATE knowledge_document
            SET status = CASE
                    WHEN current_version_id IS NULL THEN 'FAILED'
                    ELSE 'INDEXED'
                END,
                updated_at = #{now}
            WHERE id = #{documentId}
            """)
    int restoreDocumentAfterFailure(
            @Param("documentId") long documentId,
            @Param("now") Instant now
    );

    @Update("""
            UPDATE knowledge_ingestion_task
            SET status = 'FAILED', error_code = #{errorCode},
                error_message = #{errorMessage}, completed_at = #{now}
            WHERE id = #{taskId} AND status = 'RUNNING'
            """)
    int failTask(
            @Param("taskId") String taskId,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("now") Instant now
    );

    @Select("""
            SELECT id, knowledge_base_id, document_id, document_version_id,
                   operation_type, status, error_code, error_message,
                   started_at, completed_at
            FROM knowledge_ingestion_task
            WHERE id = #{taskId}
            """)
    TaskRow findTask(String taskId);

    @Select("""
            SELECT id, knowledge_base_id, document_id, document_version_id,
                   operation_type, status, error_code, error_message,
                   started_at, completed_at
            FROM knowledge_ingestion_task
            WHERE document_version_id = #{versionId}
            ORDER BY created_at DESC
            LIMIT 1
            """)
    TaskRow findTaskByVersion(long versionId);

    @Select("""
            SELECT storage_name
            FROM knowledge_document_version
            WHERE document_id = #{documentId}
            """)
    List<String> findStorageNames(long documentId);

    @Select("""
            SELECT subject_type, subject_id
            FROM knowledge_base_acl
            WHERE knowledge_base_id = #{knowledgeBaseId}
            ORDER BY subject_type, subject_id
            """)
    List<AclRow> findAcl(long knowledgeBaseId);

    @Delete("""
            DELETE FROM knowledge_base_acl
            WHERE knowledge_base_id = #{knowledgeBaseId}
            """)
    int deleteAcl(long knowledgeBaseId);

    @Insert("""
            INSERT INTO knowledge_base_acl (
                knowledge_base_id, subject_type, subject_id, created_by
            ) VALUES (
                #{knowledgeBaseId}, #{subjectType}, #{subjectId}, #{createdBy}
            )
            """)
    int insertAcl(AclWrite write);

    @Delete("""
            DELETE FROM knowledge_document
            WHERE id = #{documentId}
              AND knowledge_base_id = #{knowledgeBaseId}
              AND status <> 'PROCESSING'
            """)
    int deleteDocument(
            @Param("knowledgeBaseId") long knowledgeBaseId,
            @Param("documentId") long documentId
    );

    class BaseWrite {
        private Long id;
        private final String name;
        private final String description;
        private final String collectionName;
        private final KnowledgeBaseVisibility visibility;
        private final long createdBy;

        public BaseWrite(
                String name,
                String description,
                String collectionName,
                KnowledgeBaseVisibility visibility,
                long createdBy
        ) {
            this.name = name;
            this.description = description;
            this.collectionName = collectionName;
            this.visibility = visibility;
            this.createdBy = createdBy;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public String getCollectionName() { return collectionName; }
        public KnowledgeBaseVisibility getVisibility() { return visibility; }
        public long getCreatedBy() { return createdBy; }
    }

    class DocumentWrite {
        private Long id;
        private final long knowledgeBaseId;
        private final String name;
        private final String sourceUrl;
        private final long createdBy;

        public DocumentWrite(
                long knowledgeBaseId,
                String name,
                String sourceUrl,
                long createdBy
        ) {
            this.knowledgeBaseId = knowledgeBaseId;
            this.name = name;
            this.sourceUrl = sourceUrl;
            this.createdBy = createdBy;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public long getKnowledgeBaseId() { return knowledgeBaseId; }
        public String getName() { return name; }
        public String getSourceUrl() { return sourceUrl; }
        public long getCreatedBy() { return createdBy; }
    }

    class VersionWrite {
        private Long id;
        private final long documentId;
        private final int versionNo;
        private final String storageName;
        private final String originalName;
        private final String mediaType;
        private final long sizeBytes;
        private final String contentHash;

        public VersionWrite(
                long documentId,
                int versionNo,
                String storageName,
                String originalName,
                String mediaType,
                long sizeBytes,
                String contentHash
        ) {
            this.documentId = documentId;
            this.versionNo = versionNo;
            this.storageName = storageName;
            this.originalName = originalName;
            this.mediaType = mediaType;
            this.sizeBytes = sizeBytes;
            this.contentHash = contentHash;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public long getDocumentId() { return documentId; }
        public int getVersionNo() { return versionNo; }
        public String getStorageName() { return storageName; }
        public String getOriginalName() { return originalName; }
        public String getMediaType() { return mediaType; }
        public long getSizeBytes() { return sizeBytes; }
        public String getContentHash() { return contentHash; }
    }

    record ChunkWrite(
            String id,
            long knowledgeBaseId,
            long documentId,
            long documentVersionId,
            int chunkIndex,
            String content,
            String contentHash,
            String metadataJson
    ) {
    }

    record TaskWrite(
            String id,
            long knowledgeBaseId,
            long documentId,
            long documentVersionId,
            String operationType,
            Instant startedAt
    ) {
    }

    record BaseRow(
            long id,
            String name,
            String description,
            String collectionName,
            KnowledgeBaseVisibility visibility,
            boolean enabled,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record AclWrite(
            long knowledgeBaseId,
            String subjectType,
            long subjectId,
            long createdBy
    ) {
    }

    record AclRow(String subjectType, long subjectId) {
    }

    record DocumentRow(
            long id,
            long knowledgeBaseId,
            String name,
            String sourceUrl,
            Long currentVersionId,
            String status,
            String contentHash,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record VersionRow(
            long id,
            long documentId,
            int versionNo,
            String storageName,
            String originalName,
            String mediaType,
            long sizeBytes,
            String contentHash,
            String parserName,
            Integer characterCount,
            Integer chunkCount,
            String status,
            String errorCode,
            String errorMessage,
            Instant createdAt,
            Instant indexedAt
    ) {
    }

    record TaskRow(
            String id,
            long knowledgeBaseId,
            long documentId,
            long documentVersionId,
            String operationType,
            String status,
            String errorCode,
            String errorMessage,
            Instant startedAt,
            Instant completedAt
    ) {
    }
}
