-- TASK-0042 / MySQL 8.0
-- Persistent NaNa conversations, messages and future rolling summaries.

CREATE TABLE nana_conversation
(
    conversation_id VARCHAR(36)  NOT NULL,
    principal_type  VARCHAR(16)  NOT NULL,
    principal_id    BIGINT       NOT NULL,
    title           VARCHAR(120) NOT NULL,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    last_message_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (conversation_id),
    KEY idx_nana_conversation_owner_recent
        (principal_type, principal_id, status, last_message_at DESC),
    CONSTRAINT chk_nana_conversation_principal_type
        CHECK (principal_type IN ('USER', 'ENTERPRISE', 'ADMIN')),
    CONSTRAINT chk_nana_conversation_status
        CHECK (status IN ('ACTIVE')),
    CONSTRAINT chk_nana_conversation_title
        CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 120)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE nana_message
(
    sequence_id     BIGINT       NOT NULL AUTO_INCREMENT,
    message_id      VARCHAR(36)  NOT NULL,
    conversation_id VARCHAR(36)  NOT NULL,
    role            VARCHAR(16)  NOT NULL,
    content         MEDIUMTEXT   NULL,
    reasoning       MEDIUMTEXT   NULL,
    extensions_json JSON         NULL,
    status          VARCHAR(16)  NOT NULL,
    trace_id        VARCHAR(36)  NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (sequence_id),
    UNIQUE KEY uk_nana_message_id (message_id),
    KEY idx_nana_message_conversation_sequence
        (conversation_id, sequence_id),
    CONSTRAINT fk_nana_message_conversation
        FOREIGN KEY (conversation_id)
        REFERENCES nana_conversation (conversation_id)
        ON DELETE CASCADE,
    CONSTRAINT chk_nana_message_role
        CHECK (role IN ('user', 'assistant')),
    CONSTRAINT chk_nana_message_status
        CHECK (status IN ('STREAMING', 'COMPLETE', 'CANCELLED', 'ERROR')),
    CONSTRAINT chk_nana_message_user_complete
        CHECK (role <> 'user' OR status = 'COMPLETE'),
    CONSTRAINT chk_nana_message_user_content
        CHECK (role <> 'user' OR CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 4000)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE nana_conversation_summary
(
    id                       BIGINT      NOT NULL AUTO_INCREMENT,
    conversation_id          VARCHAR(36) NOT NULL,
    content                  TEXT        NOT NULL,
    covered_message_sequence BIGINT      NOT NULL,
    version                  INT         NOT NULL DEFAULT 1,
    created_at               DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at               DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_nana_summary_conversation (conversation_id),
    CONSTRAINT fk_nana_summary_conversation
        FOREIGN KEY (conversation_id)
        REFERENCES nana_conversation (conversation_id)
        ON DELETE CASCADE,
    CONSTRAINT chk_nana_summary_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 4000),
    CONSTRAINT chk_nana_summary_boundary
        CHECK (covered_message_sequence > 0),
    CONSTRAINT chk_nana_summary_version
        CHECK (version > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
