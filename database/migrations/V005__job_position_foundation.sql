-- TASK-0018 / MySQL 8.0
-- Establishes the JobPosition aggregate, ordered tags and immutable domain
-- events. Historical source jobs are deliberately not imported here.

CREATE TABLE job_position
(
    id                        BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Job ID',
    company_id                BIGINT       NOT NULL COMMENT 'Company owner ID',
    title                     VARCHAR(100) NOT NULL,
    employment_type           VARCHAR(24)           DEFAULT NULL,
    city                      VARCHAR(50)           DEFAULT NULL,
    address                   VARCHAR(255)          DEFAULT NULL,
    salary_min                INT UNSIGNED          DEFAULT NULL,
    salary_max                INT UNSIGNED          DEFAULT NULL,
    salary_description        VARCHAR(100)          DEFAULT NULL,
    experience_level          VARCHAR(32)           DEFAULT NULL,
    education_level           VARCHAR(24)           DEFAULT NULL,
    major_requirement         VARCHAR(255)          DEFAULT NULL,
    description               TEXT                  DEFAULT NULL,
    requirements              TEXT                  DEFAULT NULL,
    responsibilities          TEXT                  DEFAULT NULL,
    urgent                    BOOLEAN      NOT NULL DEFAULT FALSE,
    lifecycle_status          VARCHAR(24)  NOT NULL DEFAULT 'DRAFT',
    version                   INT UNSIGNED NOT NULL DEFAULT 0,
    content_version           INT UNSIGNED NOT NULL DEFAULT 0,
    submitted_content_version INT UNSIGNED          DEFAULT NULL,
    approved_content_version  INT UNSIGNED          DEFAULT NULL,
    submitted_at              DATETIME(3)           DEFAULT NULL,
    published_at              DATETIME(3)           DEFAULT NULL,
    offline_at                DATETIME(3)           DEFAULT NULL,
    expires_at                DATETIME(3)           DEFAULT NULL,
    created_at                DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at                DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_job_company_status_updated
        (company_id, lifecycle_status, updated_at DESC, id DESC),
    KEY idx_job_status_city_published
        (lifecycle_status, city, published_at DESC, id DESC),
    KEY idx_job_status_expiry_published
        (lifecycle_status, expires_at, published_at DESC, id DESC),
    KEY idx_job_status_employment_published
        (lifecycle_status, employment_type, published_at DESC, id DESC),
    KEY idx_job_status_education_published
        (lifecycle_status, education_level, published_at DESC, id DESC),
    KEY idx_job_status_salary
        (lifecycle_status, salary_min, salary_max),
    CONSTRAINT fk_job_position_company
        FOREIGN KEY (company_id) REFERENCES company (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_job_title
        CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 2 AND 100),
    CONSTRAINT chk_job_employment_type
        CHECK (
            employment_type IS NULL
            OR employment_type IN (
                'FULL_TIME',
                'PART_TIME',
                'INTERNSHIP',
                'CAMPUS_FULL_TIME'
            )
        ),
    CONSTRAINT chk_job_city
        CHECK (city IS NULL OR CHAR_LENGTH(TRIM(city)) BETWEEN 1 AND 50),
    CONSTRAINT chk_job_address
        CHECK (address IS NULL OR CHAR_LENGTH(TRIM(address)) BETWEEN 1 AND 255),
    CONSTRAINT chk_job_salary_pair
        CHECK (
            (salary_min IS NULL AND salary_max IS NULL)
            OR (
                salary_min IS NOT NULL
                AND salary_max IS NOT NULL
                AND salary_min <= salary_max
                AND salary_max <= 1000000
            )
        ),
    CONSTRAINT chk_job_salary_description
        CHECK (
            salary_description IS NULL
            OR CHAR_LENGTH(TRIM(salary_description)) BETWEEN 1 AND 100
        ),
    CONSTRAINT chk_job_experience_level
        CHECK (
            experience_level IS NULL
            OR experience_level IN (
                'ANY',
                'FRESH_GRADUATE',
                'LESS_THAN_ONE_YEAR',
                'ONE_TO_THREE_YEARS',
                'THREE_TO_FIVE_YEARS',
                'FIVE_PLUS_YEARS'
            )
        ),
    CONSTRAINT chk_job_education_level
        CHECK (
            education_level IS NULL
            OR education_level IN (
                'ANY',
                'COLLEGE',
                'BACHELOR',
                'MASTER',
                'DOCTORATE'
            )
        ),
    CONSTRAINT chk_job_major_requirement
        CHECK (
            major_requirement IS NULL
            OR CHAR_LENGTH(TRIM(major_requirement)) BETWEEN 1 AND 255
        ),
    CONSTRAINT chk_job_description
        CHECK (
            description IS NULL
            OR CHAR_LENGTH(TRIM(description)) BETWEEN 10 AND 5000
        ),
    CONSTRAINT chk_job_requirements
        CHECK (
            requirements IS NULL
            OR CHAR_LENGTH(TRIM(requirements)) BETWEEN 10 AND 5000
        ),
    CONSTRAINT chk_job_responsibilities
        CHECK (
            responsibilities IS NULL
            OR CHAR_LENGTH(TRIM(responsibilities)) BETWEEN 1 AND 5000
        ),
    CONSTRAINT chk_job_urgent
        CHECK (urgent IN (FALSE, TRUE)),
    CONSTRAINT chk_job_lifecycle_status
        CHECK (
            lifecycle_status IN (
                'DRAFT',
                'PENDING_REVIEW',
                'PUBLISHED',
                'REJECTED',
                'OFFLINE'
            )
        ),
    CONSTRAINT chk_job_versions
        CHECK (
            content_version <= version
            AND (
                submitted_content_version IS NULL
                OR submitted_content_version <= content_version
            )
            AND (
                approved_content_version IS NULL
                OR approved_content_version <= content_version
            )
        ),
    CONSTRAINT chk_job_state_versions
        CHECK (
            (
                lifecycle_status = 'DRAFT'
                AND submitted_content_version IS NULL
                AND approved_content_version IS NULL
                AND submitted_at IS NULL
            )
            OR (
                lifecycle_status = 'PENDING_REVIEW'
                AND submitted_content_version = content_version
                AND approved_content_version IS NULL
                AND submitted_at IS NOT NULL
            )
            OR (
                lifecycle_status = 'PUBLISHED'
                AND approved_content_version = content_version
                AND published_at IS NOT NULL
            )
            OR (
                lifecycle_status = 'REJECTED'
                AND submitted_content_version = content_version
                AND approved_content_version IS NULL
                AND submitted_at IS NOT NULL
            )
            OR (
                lifecycle_status = 'OFFLINE'
                AND approved_content_version = content_version
                AND published_at IS NOT NULL
                AND offline_at IS NOT NULL
            )
        ),
    CONSTRAINT chk_job_reviewed_content_complete
        CHECK (
            lifecycle_status = 'DRAFT'
            OR (
                employment_type IS NOT NULL
                AND city IS NOT NULL
                AND experience_level IS NOT NULL
                AND education_level IS NOT NULL
                AND description IS NOT NULL
                AND requirements IS NOT NULL
                AND (
                    (salary_min IS NOT NULL AND salary_max IS NOT NULL)
                    OR salary_description IS NOT NULL
                )
            )
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '职位内容、单一生命周期与双版本';

CREATE TABLE job_position_tag
(
    job_id            BIGINT      NOT NULL,
    normalized_value  VARCHAR(64) NOT NULL,
    display_value     VARCHAR(64) NOT NULL,
    sort_order        TINYINT UNSIGNED NOT NULL,
    PRIMARY KEY (job_id, normalized_value),
    KEY idx_job_tag_value (normalized_value, job_id),
    CONSTRAINT fk_job_position_tag_job
        FOREIGN KEY (job_id) REFERENCES job_position (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_job_tag_normalized
        CHECK (
            CHAR_LENGTH(TRIM(normalized_value)) BETWEEN 1 AND 64
            AND CAST(normalized_value AS BINARY)
                = CAST(LOWER(normalized_value) AS BINARY)
        ),
    CONSTRAINT chk_job_tag_display
        CHECK (CHAR_LENGTH(TRIM(display_value)) BETWEEN 1 AND 64),
    CONSTRAINT chk_job_tag_order
        CHECK (sort_order BETWEEN 0 AND 9)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '职位有序规范化标签';

CREATE TABLE job_event_record
(
    id                         BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'Job event ID',
    job_id                     BIGINT      NOT NULL,
    event_type                 VARCHAR(24) NOT NULL,
    before_status              VARCHAR(24)          DEFAULT NULL,
    after_status               VARCHAR(24) NOT NULL,
    job_version_before         INT UNSIGNED         DEFAULT NULL,
    job_version_after          INT UNSIGNED NOT NULL,
    content_version            INT UNSIGNED NOT NULL,
    reason                     VARCHAR(500)         DEFAULT NULL,
    operator_principal_type    VARCHAR(16) NOT NULL,
    operator_principal_id      BIGINT      NOT NULL,
    trace_id                   VARCHAR(64) NOT NULL,
    occurred_at                DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_job_event_job_time (job_id, occurred_at DESC, id DESC),
    KEY idx_job_event_operator_time
        (operator_principal_type, operator_principal_id, occurred_at DESC),
    CONSTRAINT fk_job_event_job
        FOREIGN KEY (job_id) REFERENCES job_position (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_job_event_type
        CHECK (
            event_type IN (
                'CREATE',
                'UPDATE_CONTENT',
                'SUBMIT_REVIEW',
                'APPROVE',
                'REJECT',
                'OFFLINE',
                'REPUBLISH',
                'RENEW'
            )
        ),
    CONSTRAINT chk_job_event_before_status
        CHECK (
            before_status IS NULL
            OR before_status IN (
                'DRAFT',
                'PENDING_REVIEW',
                'PUBLISHED',
                'REJECTED',
                'OFFLINE'
            )
        ),
    CONSTRAINT chk_job_event_after_status
        CHECK (
            after_status IN (
                'DRAFT',
                'PENDING_REVIEW',
                'PUBLISHED',
                'REJECTED',
                'OFFLINE'
            )
        ),
    CONSTRAINT chk_job_event_versions
        CHECK (
            content_version <= job_version_after
            AND (
                (
                    event_type = 'CREATE'
                    AND job_version_before IS NULL
                    AND job_version_after = 0
                )
                OR (
                    event_type <> 'CREATE'
                    AND job_version_before IS NOT NULL
                    AND job_version_after = job_version_before + 1
                )
            )
        ),
    CONSTRAINT chk_job_event_transition
        CHECK (
            (event_type = 'CREATE'
                AND before_status IS NULL
                AND after_status = 'DRAFT')
            OR (event_type = 'UPDATE_CONTENT'
                AND before_status IN ('DRAFT', 'REJECTED', 'OFFLINE')
                AND after_status = 'DRAFT')
            OR (event_type = 'SUBMIT_REVIEW'
                AND before_status = 'DRAFT'
                AND after_status = 'PENDING_REVIEW')
            OR (event_type = 'APPROVE'
                AND before_status = 'PENDING_REVIEW'
                AND after_status = 'PUBLISHED')
            OR (event_type = 'REJECT'
                AND before_status = 'PENDING_REVIEW'
                AND after_status = 'REJECTED')
            OR (event_type = 'OFFLINE'
                AND before_status = 'PUBLISHED'
                AND after_status = 'OFFLINE')
            OR (event_type = 'REPUBLISH'
                AND before_status = 'OFFLINE'
                AND after_status = 'PUBLISHED')
            OR (event_type = 'RENEW'
                AND before_status = 'PUBLISHED'
                AND after_status = 'PUBLISHED')
        ),
    CONSTRAINT chk_job_event_reason
        CHECK (
            (
                event_type = 'REJECT'
                AND reason IS NOT NULL
                AND CHAR_LENGTH(TRIM(reason)) BETWEEN 2 AND 500
            )
            OR (
                event_type <> 'REJECT'
                AND (
                    reason IS NULL
                    OR CHAR_LENGTH(TRIM(reason)) BETWEEN 1 AND 500
                )
            )
        ),
    CONSTRAINT chk_job_event_operator
        CHECK (
            operator_principal_type IN ('USER', 'ENTERPRISE', 'ADMIN')
            AND operator_principal_id > 0
        ),
    CONSTRAINT chk_job_event_actor_action
        CHECK (
            (
                event_type IN (
                    'CREATE',
                    'UPDATE_CONTENT',
                    'SUBMIT_REVIEW',
                    'OFFLINE',
                    'REPUBLISH',
                    'RENEW'
                )
                AND operator_principal_type = 'ENTERPRISE'
            )
            OR (
                event_type IN ('APPROVE', 'REJECT')
                AND operator_principal_type = 'ADMIN'
            )
        ),
    CONSTRAINT chk_job_event_trace
        CHECK (CHAR_LENGTH(TRIM(trace_id)) BETWEEN 1 AND 64)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '不可变职位领域事件与审核事实';

DELIMITER $$

CREATE TRIGGER trg_job_event_record_no_update
    BEFORE UPDATE ON job_event_record
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'job event records are immutable';
END$$

CREATE TRIGGER trg_job_event_record_no_delete
    BEFORE DELETE ON job_event_record
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'job event records are immutable';
END$$

DELIMITER ;
