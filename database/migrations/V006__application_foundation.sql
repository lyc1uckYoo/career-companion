-- TASK-0023 / MySQL 8.0
-- Establishes real job applications, immutable resume snapshots and immutable
-- lifecycle events. Historical source applications are deliberately not imported.

CREATE TABLE job_application
(
    id                      BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Application ID',
    applicant_id            BIGINT       NOT NULL COMMENT 'Applicant owner ID',
    company_id              BIGINT       NOT NULL COMMENT 'Company receiving the application',
    job_id                  BIGINT       NOT NULL COMMENT 'Submitted JobPosition ID',
    source_resume_id        BIGINT                DEFAULT NULL COMMENT 'Original resume; snapshot remains after deletion',
    source_resume_version   BIGINT UNSIGNED NOT NULL,
    job_content_version     INT UNSIGNED NOT NULL,
    job_title_snapshot      VARCHAR(100) NOT NULL,
    company_name_snapshot   VARCHAR(100) NOT NULL,
    status                  VARCHAR(24)  NOT NULL DEFAULT 'SUBMITTED',
    version                 BIGINT UNSIGNED NOT NULL DEFAULT 0,
    idempotency_key         VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    submission_request_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    submitted_at            DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at              DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    terminal_at             DATETIME(3)           DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_application_applicant_job (applicant_id, job_id),
    UNIQUE KEY uk_application_idempotency (applicant_id, idempotency_key),
    KEY idx_application_applicant_updated
        (applicant_id, updated_at DESC, id DESC),
    KEY idx_application_applicant_status
        (applicant_id, status, updated_at DESC, id DESC),
    KEY idx_application_company_submitted
        (company_id, submitted_at DESC, id DESC),
    KEY idx_application_company_status
        (company_id, status, submitted_at DESC, id DESC),
    KEY idx_application_company_job_status
        (company_id, job_id, status, submitted_at DESC, id DESC),
    CONSTRAINT fk_application_applicant
        FOREIGN KEY (applicant_id) REFERENCES applicant_account (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_application_company
        FOREIGN KEY (company_id) REFERENCES company (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_application_job
        FOREIGN KEY (job_id) REFERENCES job_position (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_application_source_resume
        FOREIGN KEY (source_resume_id) REFERENCES applicant_resume (id)
            ON UPDATE RESTRICT ON DELETE SET NULL,
    CONSTRAINT chk_application_source_versions
        CHECK (source_resume_version >= 0 AND job_content_version >= 0),
    CONSTRAINT chk_application_job_title_snapshot
        CHECK (CHAR_LENGTH(TRIM(job_title_snapshot)) BETWEEN 2 AND 100),
    CONSTRAINT chk_application_company_name_snapshot
        CHECK (CHAR_LENGTH(TRIM(company_name_snapshot)) BETWEEN 2 AND 100),
    CONSTRAINT chk_application_status
        CHECK (
            status IN (
                'SUBMITTED',
                'SCREENING',
                'INTERVIEW',
                'OFFER',
                'REJECTED',
                'WITHDRAWN'
            )
        ),
    CONSTRAINT chk_application_version
        CHECK (version >= 0),
    CONSTRAINT chk_application_idempotency_key
        CHECK (
            idempotency_key REGEXP '^[A-Za-z0-9._:-]{8,64}$'
        ),
    CONSTRAINT chk_application_request_hash
        CHECK (
            submission_request_hash REGEXP '^[0-9a-f]{64}$'
        ),
    CONSTRAINT chk_application_time_order
        CHECK (updated_at >= submitted_at),
    CONSTRAINT chk_application_terminal
        CHECK (
            (
                status IN ('REJECTED', 'WITHDRAWN')
                AND terminal_at IS NOT NULL
                AND terminal_at = updated_at
            )
            OR (
                status NOT IN ('REJECTED', 'WITHDRAWN')
                AND terminal_at IS NULL
            )
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '真实职位投递聚合根与六态当前事实';

CREATE TABLE application_resume_snapshot
(
    application_id   BIGINT       NOT NULL,
    schema_version   SMALLINT UNSIGNED NOT NULL DEFAULT 1,
    resume_title     VARCHAR(100) NOT NULL,
    template_code    VARCHAR(32)  NOT NULL,
    applicant_name   VARCHAR(64)  NOT NULL,
    phone            VARCHAR(32)  NOT NULL,
    email            VARCHAR(128) NOT NULL,
    target_position  VARCHAR(128)          DEFAULT NULL,
    avatar_url       VARCHAR(512)          DEFAULT NULL,
    completeness     TINYINT UNSIGNED NOT NULL,
    snapshot_json    JSON         NOT NULL,
    content_hash     CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (application_id),
    CONSTRAINT fk_application_snapshot_application
        FOREIGN KEY (application_id) REFERENCES job_application (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_application_snapshot_schema
        CHECK (schema_version = 1),
    CONSTRAINT chk_application_snapshot_title
        CHECK (CHAR_LENGTH(TRIM(resume_title)) BETWEEN 1 AND 100),
    CONSTRAINT chk_application_snapshot_template
        CHECK (template_code IN ('BASIC_01', 'CREATIVE_01', 'BUSINESS_01')),
    CONSTRAINT chk_application_snapshot_name
        CHECK (CHAR_LENGTH(TRIM(applicant_name)) BETWEEN 1 AND 64),
    CONSTRAINT chk_application_snapshot_phone
        CHECK (CHAR_LENGTH(TRIM(phone)) BETWEEN 1 AND 32),
    CONSTRAINT chk_application_snapshot_email
        CHECK (
            CHAR_LENGTH(TRIM(email)) BETWEEN 3 AND 128
            AND CAST(email AS BINARY) = CAST(LOWER(email) AS BINARY)
        ),
    CONSTRAINT chk_application_snapshot_target
        CHECK (
            target_position IS NULL
            OR CHAR_LENGTH(TRIM(target_position)) BETWEEN 1 AND 128
        ),
    CONSTRAINT chk_application_snapshot_avatar
        CHECK (
            avatar_url IS NULL
            OR CHAR_LENGTH(TRIM(avatar_url)) BETWEEN 1 AND 512
        ),
    CONSTRAINT chk_application_snapshot_completeness
        CHECK (completeness BETWEEN 0 AND 100),
    CONSTRAINT chk_application_snapshot_json
        CHECK (JSON_TYPE(snapshot_json) = 'OBJECT'),
    CONSTRAINT chk_application_snapshot_hash
        CHECK (content_hash REGEXP '^[0-9a-f]{64}$')
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '投递时不可变简历快照';

CREATE TABLE application_event_record
(
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Application event ID',
    application_id    BIGINT       NOT NULL,
    action            VARCHAR(32)  NOT NULL,
    before_status     VARCHAR(24)           DEFAULT NULL,
    after_status      VARCHAR(24)  NOT NULL,
    before_version    BIGINT UNSIGNED       DEFAULT NULL,
    after_version     BIGINT UNSIGNED NOT NULL,
    principal_type    VARCHAR(16)  NOT NULL,
    principal_id      BIGINT       NOT NULL,
    reason            VARCHAR(500)          DEFAULT NULL,
    occurred_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    trace_id          VARCHAR(64)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_application_event_version (application_id, after_version),
    KEY idx_application_event_time
        (application_id, occurred_at ASC, id ASC),
    KEY idx_application_event_operator
        (principal_type, principal_id, occurred_at DESC, id DESC),
    CONSTRAINT fk_application_event_application
        FOREIGN KEY (application_id) REFERENCES job_application (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_application_event_action
        CHECK (
            action IN (
                'SUBMIT',
                'START_SCREENING',
                'ENTER_INTERVIEW',
                'MAKE_OFFER',
                'REJECT',
                'WITHDRAW'
            )
        ),
    CONSTRAINT chk_application_event_before_status
        CHECK (
            before_status IS NULL
            OR before_status IN (
                'SUBMITTED',
                'SCREENING',
                'INTERVIEW',
                'OFFER',
                'REJECTED',
                'WITHDRAWN'
            )
        ),
    CONSTRAINT chk_application_event_after_status
        CHECK (
            after_status IN (
                'SUBMITTED',
                'SCREENING',
                'INTERVIEW',
                'OFFER',
                'REJECTED',
                'WITHDRAWN'
            )
        ),
    CONSTRAINT chk_application_event_versions
        CHECK (
            (
                action = 'SUBMIT'
                AND before_version IS NULL
                AND after_version = 0
            )
            OR (
                action <> 'SUBMIT'
                AND before_version IS NOT NULL
                AND after_version = before_version + 1
            )
        ),
    CONSTRAINT chk_application_event_transition
        CHECK (
            (
                action = 'SUBMIT'
                AND before_status IS NULL
                AND after_status = 'SUBMITTED'
            )
            OR (
                action = 'START_SCREENING'
                AND before_status = 'SUBMITTED'
                AND after_status = 'SCREENING'
            )
            OR (
                action = 'ENTER_INTERVIEW'
                AND before_status = 'SCREENING'
                AND after_status = 'INTERVIEW'
            )
            OR (
                action = 'MAKE_OFFER'
                AND before_status = 'INTERVIEW'
                AND after_status = 'OFFER'
            )
            OR (
                action = 'REJECT'
                AND before_status IN ('SUBMITTED', 'SCREENING', 'INTERVIEW')
                AND after_status = 'REJECTED'
            )
            OR (
                action = 'WITHDRAW'
                AND before_status IN (
                    'SUBMITTED',
                    'SCREENING',
                    'INTERVIEW',
                    'OFFER'
                )
                AND after_status = 'WITHDRAWN'
            )
        ),
    CONSTRAINT chk_application_event_reason
        CHECK (
            (
                action = 'REJECT'
                AND reason IS NOT NULL
                AND CHAR_LENGTH(TRIM(reason)) BETWEEN 2 AND 500
            )
            OR (
                action = 'WITHDRAW'
                AND (
                    reason IS NULL
                    OR CHAR_LENGTH(TRIM(reason)) BETWEEN 1 AND 500
                )
            )
            OR (
                action NOT IN ('REJECT', 'WITHDRAW')
                AND reason IS NULL
            )
        ),
    CONSTRAINT chk_application_event_principal
        CHECK (
            principal_type IN ('USER', 'ENTERPRISE')
            AND principal_id > 0
        ),
    CONSTRAINT chk_application_event_actor_action
        CHECK (
            (
                action IN ('SUBMIT', 'WITHDRAW')
                AND principal_type = 'USER'
            )
            OR (
                action IN (
                    'START_SCREENING',
                    'ENTER_INTERVIEW',
                    'MAKE_OFFER',
                    'REJECT'
                )
                AND principal_type = 'ENTERPRISE'
            )
        ),
    CONSTRAINT chk_application_event_trace
        CHECK (CHAR_LENGTH(TRIM(trace_id)) BETWEEN 1 AND 64)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '不可变投递领域事件';

DELIMITER $$

CREATE TRIGGER trg_application_snapshot_no_update
    BEFORE UPDATE ON application_resume_snapshot
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'application resume snapshots are immutable';
END$$

CREATE TRIGGER trg_application_snapshot_no_delete
    BEFORE DELETE ON application_resume_snapshot
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'application resume snapshots are immutable';
END$$

CREATE TRIGGER trg_application_event_no_update
    BEFORE UPDATE ON application_event_record
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'application event records are immutable';
END$$

CREATE TRIGGER trg_application_event_no_delete
    BEFORE DELETE ON application_event_record
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'application event records are immutable';
END$$

DELIMITER ;
