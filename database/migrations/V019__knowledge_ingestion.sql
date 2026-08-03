-- TASK-0043 / MySQL 8.0
-- Knowledge-base document versions, chunks and ingestion task state.

CREATE TABLE knowledge_base
(
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    name            VARCHAR(120) NOT NULL,
    description     VARCHAR(500) NULL,
    collection_name VARCHAR(120) NOT NULL,
    enabled         TINYINT(1)   NOT NULL DEFAULT 1,
    created_by      BIGINT       NOT NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_knowledge_base_name (name),
    KEY idx_knowledge_base_collection (collection_name),
    CONSTRAINT fk_knowledge_base_creator
        FOREIGN KEY (created_by) REFERENCES admin_account (id),
    CONSTRAINT chk_knowledge_base_name
        CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 1 AND 120)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE knowledge_document
(
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    knowledge_base_id  BIGINT       NOT NULL,
    name               VARCHAR(255) NOT NULL,
    source_url         VARCHAR(1000) NULL,
    current_version_id BIGINT       NULL,
    status             VARCHAR(16)  NOT NULL DEFAULT 'UPLOADED',
    content_hash       CHAR(64)     NULL,
    created_by         BIGINT       NOT NULL,
    created_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_knowledge_document_base (knowledge_base_id, status),
    CONSTRAINT fk_knowledge_document_base
        FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_base (id),
    CONSTRAINT fk_knowledge_document_creator
        FOREIGN KEY (created_by) REFERENCES admin_account (id),
    CONSTRAINT chk_knowledge_document_status
        CHECK (status IN ('UPLOADED', 'PROCESSING', 'INDEXED', 'FAILED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE knowledge_document_version
(
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    document_id       BIGINT        NOT NULL,
    version_no        INT           NOT NULL,
    storage_name      VARCHAR(255)  NOT NULL,
    original_name     VARCHAR(255)  NOT NULL,
    media_type        VARCHAR(160)  NOT NULL,
    size_bytes        BIGINT        NOT NULL,
    content_hash      CHAR(64)      NOT NULL,
    parser_name       VARCHAR(64)   NULL,
    character_count   INT           NULL,
    chunk_count       INT           NULL,
    status            VARCHAR(16)   NOT NULL DEFAULT 'UPLOADED',
    error_code        VARCHAR(80)   NULL,
    error_message     VARCHAR(1000) NULL,
    created_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    indexed_at        DATETIME(3)   NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_knowledge_document_version (document_id, version_no),
    KEY idx_knowledge_version_status (status, created_at),
    CONSTRAINT fk_knowledge_version_document
        FOREIGN KEY (document_id) REFERENCES knowledge_document (id)
        ON DELETE CASCADE,
    CONSTRAINT chk_knowledge_version_number CHECK (version_no > 0),
    CONSTRAINT chk_knowledge_version_size CHECK (size_bytes > 0),
    CONSTRAINT chk_knowledge_version_status
        CHECK (status IN ('UPLOADED', 'PROCESSING', 'INDEXED', 'FAILED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

ALTER TABLE knowledge_document
    ADD CONSTRAINT fk_knowledge_document_current_version
        FOREIGN KEY (current_version_id)
        REFERENCES knowledge_document_version (id)
        ON DELETE SET NULL;

CREATE TABLE knowledge_document_chunk
(
    id                 VARCHAR(36)  NOT NULL,
    knowledge_base_id  BIGINT       NOT NULL,
    document_id        BIGINT       NOT NULL,
    document_version_id BIGINT      NOT NULL,
    chunk_index        INT          NOT NULL,
    content            MEDIUMTEXT   NOT NULL,
    content_hash       CHAR(64)     NOT NULL,
    metadata_json      JSON         NOT NULL,
    enabled            TINYINT(1)   NOT NULL DEFAULT 0,
    created_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_knowledge_chunk_order
        (document_version_id, chunk_index),
    KEY idx_knowledge_chunk_active
        (knowledge_base_id, document_id, enabled),
    CONSTRAINT fk_knowledge_chunk_base
        FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_base (id),
    CONSTRAINT fk_knowledge_chunk_document
        FOREIGN KEY (document_id) REFERENCES knowledge_document (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_knowledge_chunk_version
        FOREIGN KEY (document_version_id)
        REFERENCES knowledge_document_version (id)
        ON DELETE CASCADE,
    CONSTRAINT chk_knowledge_chunk_index CHECK (chunk_index >= 0),
    CONSTRAINT chk_knowledge_chunk_content
        CHECK (CHAR_LENGTH(TRIM(content)) > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE knowledge_ingestion_task
(
    id                  VARCHAR(36)   NOT NULL,
    knowledge_base_id   BIGINT        NOT NULL,
    document_id         BIGINT        NOT NULL,
    document_version_id BIGINT        NOT NULL,
    operation_type      VARCHAR(16)   NOT NULL,
    status              VARCHAR(16)   NOT NULL,
    error_code          VARCHAR(80)   NULL,
    error_message       VARCHAR(1000) NULL,
    started_at          DATETIME(3)   NOT NULL,
    completed_at        DATETIME(3)   NULL,
    created_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_knowledge_task_document (document_id, created_at DESC),
    CONSTRAINT fk_knowledge_task_base
        FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_base (id),
    CONSTRAINT fk_knowledge_task_document
        FOREIGN KEY (document_id) REFERENCES knowledge_document (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_knowledge_task_version
        FOREIGN KEY (document_version_id)
        REFERENCES knowledge_document_version (id)
        ON DELETE CASCADE,
    CONSTRAINT chk_knowledge_task_operation
        CHECK (operation_type IN ('ADD', 'UPDATE', 'REINDEX')),
    CONSTRAINT chk_knowledge_task_status
        CHECK (status IN ('RUNNING', 'SUCCEEDED', 'FAILED', 'SKIPPED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
