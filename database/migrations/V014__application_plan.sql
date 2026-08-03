-- Applicant-owned manual job tracking, isolated from real job applications.

CREATE TABLE application_plan (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    applicant_id    BIGINT       NOT NULL,
    company_id      BIGINT                DEFAULT NULL,
    job_id          BIGINT                DEFAULT NULL,
    resume_id       BIGINT                DEFAULT NULL,
    company_name    VARCHAR(100) NOT NULL,
    position_title  VARCHAR(100) NOT NULL,
    status          VARCHAR(16)  NOT NULL DEFAULT 'PLANNED',
    remark          VARCHAR(500)          DEFAULT NULL,
    reminder_at     DATETIME(3)           DEFAULT NULL,
    version         INT UNSIGNED NOT NULL DEFAULT 0,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_application_plan_applicant_job (applicant_id, job_id),
    KEY idx_application_plan_page
        (applicant_id, status, updated_at DESC, id DESC),
    KEY idx_application_plan_reminder
        (applicant_id, reminder_at ASC, id ASC),
    CONSTRAINT fk_application_plan_applicant
        FOREIGN KEY (applicant_id) REFERENCES applicant_account (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_application_plan_company
        FOREIGN KEY (company_id) REFERENCES company (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_application_plan_job
        FOREIGN KEY (job_id) REFERENCES job_position (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_application_plan_resume
        FOREIGN KEY (resume_id) REFERENCES applicant_resume (id)
        ON UPDATE RESTRICT ON DELETE SET NULL,
    CONSTRAINT chk_application_plan_company_name
        CHECK (CHAR_LENGTH(TRIM(company_name)) BETWEEN 1 AND 100),
    CONSTRAINT chk_application_plan_position_title
        CHECK (CHAR_LENGTH(TRIM(position_title)) BETWEEN 1 AND 100),
    CONSTRAINT chk_application_plan_status
        CHECK (status IN ('PLANNED', 'SUBMITTED')),
    CONSTRAINT chk_application_plan_remark
        CHECK (
            remark IS NULL
            OR CHAR_LENGTH(TRIM(remark)) BETWEEN 1 AND 500
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Applicant-owned manual job application plans';
