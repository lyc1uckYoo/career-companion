-- Knowledge-base audience visibility and explicit restricted ACL.

ALTER TABLE knowledge_base
    ADD COLUMN visibility VARCHAR(16) NOT NULL DEFAULT 'AUTHENTICATED'
        AFTER collection_name,
    ADD CONSTRAINT chk_knowledge_base_visibility
        CHECK (visibility IN (
            'AUTHENTICATED', 'APPLICANT', 'ENTERPRISE', 'ADMIN', 'RESTRICTED'
        ));

CREATE TABLE knowledge_base_acl
(
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    knowledge_base_id BIGINT      NOT NULL,
    subject_type      VARCHAR(16) NOT NULL,
    subject_id        BIGINT      NOT NULL,
    created_by        BIGINT      NOT NULL,
    created_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_knowledge_base_acl_subject
        (knowledge_base_id, subject_type, subject_id),
    KEY idx_knowledge_acl_subject
        (subject_type, subject_id, knowledge_base_id),
    CONSTRAINT fk_knowledge_acl_base
        FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_base (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_knowledge_acl_creator
        FOREIGN KEY (created_by) REFERENCES admin_account (id),
    CONSTRAINT chk_knowledge_acl_subject_type
        CHECK (subject_type IN ('USER', 'ENTERPRISE')),
    CONSTRAINT chk_knowledge_acl_subject_id CHECK (subject_id > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
