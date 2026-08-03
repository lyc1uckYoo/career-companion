-- TASK-0010 / MySQL 8.0
-- Creates the applicant-owned resume aggregate and its ordered child collections.

CREATE TABLE applicant_resume
(
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    applicant_id         BIGINT       NOT NULL,
    title                VARCHAR(100) NOT NULL,
    description          VARCHAR(500)          DEFAULT NULL,
    status               VARCHAR(16)  NOT NULL DEFAULT 'DRAFT',
    is_default           TINYINT(1)   NOT NULL DEFAULT 0,
    default_applicant_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN is_default = 1 THEN applicant_id ELSE NULL END) STORED,
    template_code        VARCHAR(32)  NOT NULL DEFAULT 'BASIC_01',
    name                 VARCHAR(64)  NOT NULL,
    phone                VARCHAR(32)  NOT NULL,
    email                VARCHAR(128) NOT NULL,
    target_position      VARCHAR(128)          DEFAULT NULL,
    avatar_url           VARCHAR(512)          DEFAULT NULL,
    completeness         TINYINT UNSIGNED NOT NULL DEFAULT 0,
    version              BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                            ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_resume_single_default (default_applicant_id),
    KEY idx_resume_applicant_list (applicant_id, is_default, updated_at, id),
    KEY idx_resume_applicant_owner (applicant_id, id),
    KEY idx_resume_applicant_status (applicant_id, status, updated_at, id),
    CONSTRAINT fk_applicant_resume_account
        FOREIGN KEY (applicant_id) REFERENCES applicant_account (id)
            ON UPDATE RESTRICT
            ON DELETE RESTRICT,
    CONSTRAINT chk_applicant_resume_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'ARCHIVED')),
    CONSTRAINT chk_applicant_resume_template
        CHECK (template_code IN ('BASIC_01', 'CREATIVE_01', 'BUSINESS_01')),
    CONSTRAINT chk_applicant_resume_default_status
        CHECK (is_default = 0 OR status = 'ACTIVE'),
    CONSTRAINT chk_applicant_resume_completeness
        CHECK (completeness BETWEEN 0 AND 100),
    CONSTRAINT chk_applicant_resume_version
        CHECK (version >= 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '求职者简历聚合根';

CREATE TABLE resume_education
(
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    resume_id    BIGINT        NOT NULL,
    school_name  VARCHAR(128)  NOT NULL,
    major_name   VARCHAR(128)  NOT NULL,
    degree       VARCHAR(64)            DEFAULT NULL,
    start_month  CHAR(7)       NOT NULL,
    end_month    CHAR(7)                DEFAULT NULL,
    is_current   TINYINT(1)    NOT NULL DEFAULT 0,
    description  VARCHAR(2000)          DEFAULT NULL,
    sort_order   SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    KEY idx_resume_education_order (resume_id, sort_order, id),
    CONSTRAINT fk_resume_education_resume
        FOREIGN KEY (resume_id) REFERENCES applicant_resume (id)
            ON UPDATE RESTRICT
            ON DELETE CASCADE,
    CONSTRAINT chk_resume_education_start_month
        CHECK (start_month REGEXP '^[0-9]{4}-(0[1-9]|1[0-2])$'),
    CONSTRAINT chk_resume_education_end_month
        CHECK (
            end_month IS NULL
            OR end_month REGEXP '^[0-9]{4}-(0[1-9]|1[0-2])$'
        ),
    CONSTRAINT chk_resume_education_period
        CHECK (
            (is_current = 1 AND end_month IS NULL)
            OR
            (is_current = 0 AND (end_month IS NULL OR end_month >= start_month))
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '简历教育经历';

CREATE TABLE resume_experience
(
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    resume_id        BIGINT        NOT NULL,
    company_name     VARCHAR(128)  NOT NULL,
    position         VARCHAR(128)  NOT NULL,
    employment_type  VARCHAR(16)   NOT NULL DEFAULT 'FULL_TIME',
    start_month      CHAR(7)       NOT NULL,
    end_month        CHAR(7)                DEFAULT NULL,
    is_current       TINYINT(1)    NOT NULL DEFAULT 0,
    description      VARCHAR(4000)          DEFAULT NULL,
    sort_order       SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    KEY idx_resume_experience_order (resume_id, sort_order, id),
    CONSTRAINT fk_resume_experience_resume
        FOREIGN KEY (resume_id) REFERENCES applicant_resume (id)
            ON UPDATE RESTRICT
            ON DELETE CASCADE,
    CONSTRAINT chk_resume_experience_type
        CHECK (employment_type IN ('FULL_TIME', 'INTERNSHIP', 'PART_TIME', 'PROJECT')),
    CONSTRAINT chk_resume_experience_start_month
        CHECK (start_month REGEXP '^[0-9]{4}-(0[1-9]|1[0-2])$'),
    CONSTRAINT chk_resume_experience_end_month
        CHECK (
            end_month IS NULL
            OR end_month REGEXP '^[0-9]{4}-(0[1-9]|1[0-2])$'
        ),
    CONSTRAINT chk_resume_experience_period
        CHECK (
            (is_current = 1 AND end_month IS NULL)
            OR
            (is_current = 0 AND (end_month IS NULL OR end_month >= start_month))
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '简历工作经历';

CREATE TABLE resume_skill
(
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    resume_id   BIGINT       NOT NULL,
    skill_name  VARCHAR(64)  NOT NULL,
    sort_order  SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_resume_skill_name (resume_id, skill_name),
    KEY idx_resume_skill_order (resume_id, sort_order, id),
    CONSTRAINT fk_resume_skill_resume
        FOREIGN KEY (resume_id) REFERENCES applicant_resume (id)
            ON UPDATE RESTRICT
            ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '简历技能';
