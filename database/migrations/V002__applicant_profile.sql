-- TASK-0009 / MySQL 8.0
-- Adds the applicant-owned profile extension without changing authentication fields.

CREATE TABLE applicant_profile
(
    applicant_id     BIGINT       NOT NULL COMMENT 'USER principalId and applicant_account FK',
    gender           VARCHAR(16)  NOT NULL DEFAULT 'UNSPECIFIED',
    school_name      VARCHAR(128)          DEFAULT NULL,
    major_name       VARCHAR(128)          DEFAULT NULL,
    education_level  VARCHAR(16)           DEFAULT NULL,
    graduation_year  SMALLINT              DEFAULT NULL,
    version          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                      ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (applicant_id),
    CONSTRAINT fk_applicant_profile_account
        FOREIGN KEY (applicant_id) REFERENCES applicant_account (id)
            ON UPDATE RESTRICT
            ON DELETE CASCADE,
    CONSTRAINT chk_applicant_profile_gender
        CHECK (gender IN ('UNSPECIFIED', 'FEMALE', 'MALE')),
    CONSTRAINT chk_applicant_profile_education
        CHECK (
            education_level IS NULL
            OR education_level IN ('COLLEGE', 'BACHELOR', 'MASTER', 'DOCTORATE')
        ),
    CONSTRAINT chk_applicant_profile_graduation_year
        CHECK (
            graduation_year IS NULL
            OR graduation_year BETWEEN 1900 AND 2100
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '求职者资料扩展';
