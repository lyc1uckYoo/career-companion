-- TASK-0013 / MySQL 8.0
-- Establishes the Company aggregate, immutable review facts and one-to-one
-- ownership from enterprise_account. Existing accounts are migrated to a
-- deterministic DRAFT placeholder before company_id becomes mandatory.

CREATE TABLE company
(
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Company ID',
    name            VARCHAR(100) NOT NULL COMMENT '企业名称',
    logo_url        VARCHAR(512)          DEFAULT NULL COMMENT '服务端签发的本地定位符或保留的历史HTTPS URL',
    industry        VARCHAR(100)          DEFAULT NULL,
    city            VARCHAR(50)           DEFAULT NULL,
    address         VARCHAR(255)          DEFAULT NULL,
    website_url     VARCHAR(512)          DEFAULT NULL,
    recruitment_url VARCHAR(512)          DEFAULT NULL,
    scale_code      TINYINT UNSIGNED      DEFAULT NULL COMMENT '1..5',
    description     VARCHAR(2000)         DEFAULT NULL,
    review_status   VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
        COMMENT 'DRAFT/PENDING_REVIEW/APPROVED/REJECTED',
    profile_version INT UNSIGNED NOT NULL DEFAULT 0,
    submitted_at    DATETIME(3)           DEFAULT NULL COMMENT '最近一次有效提交时间；资料变化后清空',
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_company_review_queue (review_status, submitted_at DESC, id DESC),
    CONSTRAINT chk_company_name
        CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 2 AND 100),
    CONSTRAINT chk_company_logo_url
        CHECK (logo_url IS NULL OR CHAR_LENGTH(TRIM(logo_url)) BETWEEN 1 AND 512),
    CONSTRAINT chk_company_industry
        CHECK (industry IS NULL OR CHAR_LENGTH(TRIM(industry)) BETWEEN 1 AND 100),
    CONSTRAINT chk_company_city
        CHECK (city IS NULL OR CHAR_LENGTH(TRIM(city)) BETWEEN 1 AND 50),
    CONSTRAINT chk_company_address
        CHECK (address IS NULL OR CHAR_LENGTH(TRIM(address)) BETWEEN 1 AND 255),
    CONSTRAINT chk_company_website_url
        CHECK (
            website_url IS NULL
            OR (
                CHAR_LENGTH(TRIM(website_url)) BETWEEN 1 AND 512
                AND TRIM(website_url) REGEXP '^https?://'
            )
        ),
    CONSTRAINT chk_company_recruitment_url
        CHECK (
            recruitment_url IS NULL
            OR (
                CHAR_LENGTH(TRIM(recruitment_url)) BETWEEN 1 AND 512
                AND TRIM(recruitment_url) REGEXP '^https?://'
            )
        ),
    CONSTRAINT chk_company_scale
        CHECK (scale_code IS NULL OR scale_code BETWEEN 1 AND 5),
    CONSTRAINT chk_company_description
        CHECK (
            description IS NULL
            OR CHAR_LENGTH(TRIM(description)) BETWEEN 1 AND 2000
        ),
    CONSTRAINT chk_company_review_status
        CHECK (review_status IN ('DRAFT', 'PENDING_REVIEW', 'APPROVED', 'REJECTED')),
    CONSTRAINT chk_company_submission_time
        CHECK (
            (review_status = 'DRAFT' AND submitted_at IS NULL)
            OR review_status = 'REJECTED'
            OR (review_status IN ('PENDING_REVIEW', 'APPROVED') AND submitted_at IS NOT NULL)
        ),
    CONSTRAINT chk_company_review_profile_complete
        CHECK (
            review_status NOT IN ('PENDING_REVIEW', 'APPROVED')
            OR (
                CHAR_LENGTH(TRIM(name)) BETWEEN 2 AND 100
                AND industry IS NOT NULL
                AND CHAR_LENGTH(TRIM(industry)) BETWEEN 1 AND 100
                AND city IS NOT NULL
                AND CHAR_LENGTH(TRIM(city)) BETWEEN 1 AND 50
                AND scale_code BETWEEN 1 AND 5
            )
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '企业公开资料与审核状态';

-- Migration-only placeholder rule. The +19000 mapping is not a domain
-- invariant; it preserves the accepted local demo mapping 2001 -> 21001.
-- A duplicate target Company ID deliberately aborts the migration rather than
-- guessing ownership when legacy data violates one-account-one-Company.
INSERT INTO company
    (id, name, review_status, profile_version)
SELECT
    COALESCE(company_id, id + 19000),
    LEFT(CONCAT('待完善企业-', id), 100),
    'DRAFT',
    0
FROM enterprise_account;

UPDATE enterprise_account
SET company_id = COALESCE(company_id, id + 19000),
    status = IF(status = 'DISABLED', 'DISABLED', 'PENDING_REVIEW'),
    version = version + 1
WHERE company_id IS NULL
   OR status = 'ACTIVE';

ALTER TABLE enterprise_account
    MODIFY COLUMN company_id BIGINT NOT NULL COMMENT '一对一Company ID',
    ADD CONSTRAINT uk_enterprise_company UNIQUE (company_id),
    ADD CONSTRAINT fk_enterprise_company
        FOREIGN KEY (company_id) REFERENCES company (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT;

CREATE TABLE enterprise_review_record
(
    id                      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '审核记录ID',
    company_id              BIGINT       NOT NULL,
    submitted_profile_version INT UNSIGNED NOT NULL COMMENT '被审核的Company资料版本',
    before_status           VARCHAR(24)  NOT NULL DEFAULT 'PENDING_REVIEW',
    after_status            VARCHAR(24)  NOT NULL,
    decision                VARCHAR(16)  NOT NULL COMMENT 'APPROVE/REJECT',
    reason                  VARCHAR(500)          DEFAULT NULL,
    reviewer_principal_type VARCHAR(16)  NOT NULL DEFAULT 'ADMIN',
    reviewer_principal_id   BIGINT       NOT NULL,
    trace_id                VARCHAR(64)  NOT NULL,
    reviewed_at             DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_enterprise_review_company_time (company_id, reviewed_at DESC),
    KEY idx_enterprise_review_reviewer_time (reviewer_principal_id, reviewed_at DESC),
    CONSTRAINT fk_enterprise_review_company
        FOREIGN KEY (company_id) REFERENCES company (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_enterprise_review_admin
        FOREIGN KEY (reviewer_principal_id) REFERENCES admin_account (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_enterprise_review_before_status
        CHECK (before_status = 'PENDING_REVIEW'),
    CONSTRAINT chk_enterprise_review_after_status
        CHECK (after_status IN ('APPROVED', 'REJECTED')),
    CONSTRAINT chk_enterprise_review_decision
        CHECK (decision IN ('APPROVE', 'REJECT')),
    CONSTRAINT chk_enterprise_review_result
        CHECK (
            (
                decision = 'APPROVE'
                AND after_status = 'APPROVED'
                AND (
                    reason IS NULL
                    OR CHAR_LENGTH(TRIM(reason)) BETWEEN 1 AND 500
                )
            )
            OR
            (
                decision = 'REJECT'
                AND after_status = 'REJECTED'
                AND reason IS NOT NULL
                AND CHAR_LENGTH(TRIM(reason)) BETWEEN 2 AND 500
            )
        ),
    CONSTRAINT chk_enterprise_review_principal_type
        CHECK (reviewer_principal_type = 'ADMIN'),
    CONSTRAINT chk_enterprise_review_trace
        CHECK (CHAR_LENGTH(TRIM(trace_id)) BETWEEN 1 AND 64)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '不可变企业审核决定记录';

DELIMITER $$

CREATE TRIGGER trg_enterprise_review_record_no_update
    BEFORE UPDATE ON enterprise_review_record
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'enterprise review records are immutable';
END$$

CREATE TRIGGER trg_enterprise_review_record_no_delete
    BEFORE DELETE ON enterprise_review_record
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'enterprise review records are immutable';
END$$

DELIMITER ;
