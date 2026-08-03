-- TASK-0036 / SP-02
-- Applicant-private Application workspace plus structured, redacted operation logs.

CREATE TABLE application_workspace (
    application_id      BIGINT       NOT NULL,
    remark              VARCHAR(500)          DEFAULT NULL,
    reminder_at         DATETIME(3)           DEFAULT NULL,
    recap_outcome       VARCHAR(32)            DEFAULT NULL,
    recap_completed_at  DATETIME(3)           DEFAULT NULL,
    version             INT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (application_id),
    KEY idx_workspace_reminder (reminder_at ASC, application_id ASC),
    KEY idx_workspace_recap (recap_completed_at DESC, application_id DESC),
    CONSTRAINT fk_workspace_application
        FOREIGN KEY (application_id) REFERENCES job_application (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_workspace_remark
        CHECK (
            remark IS NULL
            OR (CHAR_LENGTH(TRIM(remark)) BETWEEN 1 AND 500)
        ),
    CONSTRAINT chk_workspace_recap_outcome
        CHECK (
            recap_outcome IS NULL
            OR recap_outcome IN (
                'NO_OFFER',
                'ONBOARDED',
                'COMPANY_REJECTED',
                'APPLICANT_DECLINED'
            )
        ),
    CONSTRAINT chk_workspace_recap_pair
        CHECK (
            (recap_outcome IS NULL AND recap_completed_at IS NULL)
            OR
            (recap_outcome IS NOT NULL AND recap_completed_at IS NOT NULL)
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Applicant-private notes, reminder and recap for an Application';

CREATE TABLE application_note (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    application_id  BIGINT       NOT NULL,
    content         VARCHAR(2000) NOT NULL,
    version         INT UNSIGNED NOT NULL DEFAULT 0,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_application_note_page (application_id, created_at ASC, id ASC),
    CONSTRAINT fk_application_note_application
        FOREIGN KEY (application_id) REFERENCES job_application (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_application_note_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 2000)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Applicant-private notes owned through their parent Application';

CREATE TABLE operation_log (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    actor_type   VARCHAR(16)  NOT NULL,
    actor_id     BIGINT                DEFAULT NULL,
    module       VARCHAR(64)  NOT NULL,
    action       VARCHAR(64)  NOT NULL,
    target_type  VARCHAR(32)           DEFAULT NULL,
    target_id    BIGINT                DEFAULT NULL,
    result       VARCHAR(16)  NOT NULL,
    error_code   VARCHAR(64)           DEFAULT NULL,
    duration_ms  BIGINT UNSIGNED NOT NULL,
    trace_id     VARCHAR(64)  NOT NULL,
    occurred_at  DATETIME(3)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_operation_log_time (occurred_at DESC, id DESC),
    KEY idx_operation_log_actor (actor_type, occurred_at DESC, id DESC),
    KEY idx_operation_log_filter (module, result, occurred_at DESC, id DESC),
    KEY idx_operation_log_trace (trace_id, id),
    CONSTRAINT chk_operation_log_actor
        CHECK (
            (actor_type = 'SYSTEM' AND actor_id IS NULL)
            OR
            (actor_type IN ('USER', 'ENTERPRISE', 'ADMIN') AND actor_id IS NOT NULL)
        ),
    CONSTRAINT chk_operation_log_module
        CHECK (module IN ('AUTH', 'APPLICATION_WORKSPACE', 'ADMIN_USER', 'ADMIN_ACCOUNT')),
    CONSTRAINT chk_operation_log_action
        CHECK (
            action IN (
                'APPLICANT_REGISTER',
                'ENTERPRISE_REGISTER',
                'PASSWORD_RESET',
                'PASSWORD_CHANGE',
                'WORKSPACE_UPDATE',
                'NOTE_CREATE',
                'NOTE_UPDATE',
                'NOTE_DELETE',
                'RECAP_COMPLETE',
                'ADMIN_USER_STATUS_UPDATE',
                'ADMIN_ACCOUNT_CREATE',
                'ADMIN_ACCOUNT_UPDATE',
                'ADMIN_ACCOUNT_STATUS_UPDATE'
            )
        ),
    CONSTRAINT chk_operation_log_target
        CHECK (
            (target_type IS NULL AND target_id IS NULL)
            OR
            (
                target_type IN (
                    'APPLICANT_ACCOUNT',
                    'ENTERPRISE_ACCOUNT',
                    'APPLICATION',
                    'APPLICATION_NOTE',
                    'ADMIN_ACCOUNT'
                )
                AND target_id IS NOT NULL
            )
        ),
    CONSTRAINT chk_operation_log_result
        CHECK (
            (result = 'SUCCESS' AND error_code IS NULL)
            OR
            (
                result = 'FAILURE'
                AND error_code IS NOT NULL
                AND CHAR_LENGTH(TRIM(error_code)) BETWEEN 1 AND 64
            )
        ),
    CONSTRAINT chk_operation_log_trace
        CHECK (CHAR_LENGTH(TRIM(trace_id)) BETWEEN 1 AND 64)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Structured operation metadata without request bodies or contact data';

ALTER TABLE applicant_account
    ADD KEY idx_applicant_account_created (created_at ASC, id ASC);
ALTER TABLE applicant_resume
    ADD KEY idx_applicant_resume_created (created_at ASC, id ASC);
ALTER TABLE company
    ADD KEY idx_company_created (created_at ASC, id ASC);
ALTER TABLE job_position
    ADD KEY idx_job_position_created (created_at ASC, id ASC);
ALTER TABLE job_application
    ADD KEY idx_application_applicant_submitted
        (applicant_id, submitted_at DESC, id DESC);
