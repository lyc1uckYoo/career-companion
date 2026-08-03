-- TASK-0023 deterministic verification.
-- Preconditions: V001..V006 have been applied to a disposable database.

DELIMITER $$

DROP PROCEDURE IF EXISTS assert_application_equals$$
CREATE PROCEDURE assert_application_equals(
    IN assertion_name VARCHAR(128),
    IN expected_value BIGINT,
    IN actual_value BIGINT
)
BEGIN
    DECLARE failure_message VARCHAR(255);

    IF NOT (actual_value <=> expected_value) THEN
        SET failure_message = CONCAT(
            assertion_name,
            ': expected ',
            expected_value,
            ', actual ',
            actual_value
        );
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = failure_message;
    END IF;
END$$

DROP PROCEDURE IF EXISTS verify_application_constraints$$
CREATE PROCEDURE verify_application_constraints()
BEGIN
    DECLARE rejected BOOLEAN DEFAULT FALSE;
    DECLARE observed_count BIGINT DEFAULT 0;

    INSERT INTO applicant_account
        (id, username, password_hash, password_algorithm, nickname, phone,
         email, status)
    VALUES
        (98901, 'application-schema-user',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', '投递结构求职者', '13800009891',
         'application.schema@example.test', 'ACTIVE');

    INSERT INTO company
        (id, name, industry, city, scale_code, review_status, submitted_at)
    VALUES
        (98911, '投递结构测试企业', '互联网', '杭州', 3,
         'APPROVED', '2026-01-01 00:00:00.000');

    INSERT INTO enterprise_account
        (id, username, password_hash, password_algorithm, company_id, status)
    VALUES
        (98921, 'application-schema-owner',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', 98911, 'ACTIVE');

    INSERT INTO job_position
        (id, company_id, title, employment_type, city, salary_min, salary_max,
         experience_level, education_level, description, requirements,
         lifecycle_status, version, content_version,
         submitted_content_version, approved_content_version, submitted_at,
         published_at, expires_at)
    VALUES
        (98931, 98911, '投递结构测试职位', 'FULL_TIME', '杭州', 10000, 20000,
         'FRESH_GRADUATE', 'BACHELOR',
         '用于验证投递结构、快照和不可变事件。',
         '熟悉Java、数据库和自动化测试。',
         'PUBLISHED', 2, 0, 0, 0, '2026-01-01 00:00:00.000',
         '2026-01-02 00:00:00.000', '2099-01-01 00:00:00.000');

    INSERT INTO applicant_resume
        (id, applicant_id, title, description, status, is_default,
         template_code, name, phone, email, target_position, completeness,
         version)
    VALUES
        (98941, 98901, '投递结构测试简历', '用于结构测试', 'ACTIVE', 0,
         'BASIC_01', '投递结构求职者', '13800009891',
         'application.schema@example.test', 'Java工程师', 80, 0);

    INSERT INTO job_application
        (id, applicant_id, company_id, job_id, source_resume_id,
         source_resume_version, job_content_version, job_title_snapshot,
         company_name_snapshot, status, version, idempotency_key,
         submission_request_hash, submitted_at, updated_at)
    VALUES
        (98951, 98901, 98911, 98931, 98941, 0, 0,
         '投递结构测试职位', '投递结构测试企业', 'SUBMITTED', 0,
         'schema-app-98951',
         SHA2('{"jobId":98931,"resumeId":98941}', 256),
         '2026-01-03 00:00:00.000', '2026-01-03 00:00:00.000');

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_application
            (id, applicant_id, company_id, job_id, source_resume_id,
             source_resume_version, job_content_version, job_title_snapshot,
             company_name_snapshot, status, version, idempotency_key,
             submission_request_hash, submitted_at, updated_at)
        VALUES
            (98952, 98901, 98911, 98931, 98941, 0, 0,
             '重复投递测试职位', '投递结构测试企业', 'SUBMITTED', 0,
             'schema-app-98952',
             SHA2('{"jobId":98931,"resumeId":98941}', 256),
             '2026-01-03 00:00:00.000', '2026-01-03 00:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'duplicate applicant and job was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_application
            (id, applicant_id, company_id, job_id, source_resume_id,
             source_resume_version, job_content_version, job_title_snapshot,
             company_name_snapshot, status, version, idempotency_key,
             submission_request_hash, submitted_at, updated_at, terminal_at)
        VALUES
            (98953, 98901, 98911, 98931, 98941, 0, 0,
             '错误终态测试职位', '投递结构测试企业', 'REJECTED', 1,
             'schema-app-98953',
             SHA2('{"jobId":98931,"resumeId":98941}', 256),
             '2026-01-03 00:00:00.000', '2026-01-03 01:00:00.000', NULL);
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid terminal application was accepted';
    END IF;

    INSERT INTO application_resume_snapshot
        (application_id, schema_version, resume_title, template_code,
         applicant_name, phone, email, target_position, completeness,
         snapshot_json, content_hash, created_at)
    VALUES
        (98951, 1, '投递结构测试简历', 'BASIC_01', '投递结构求职者',
         '13800009891', 'application.schema@example.test', 'Java工程师', 80,
         JSON_OBJECT(
             'title', '投递结构测试简历',
             'description', '用于结构测试',
             'templateCode', 'BASIC_01',
             'name', '投递结构求职者',
             'phone', '13800009891',
             'email', 'application.schema@example.test',
             'targetPosition', 'Java工程师',
             'avatarUrl', NULL,
             'completeness', 80,
             'education', JSON_ARRAY(),
             'experiences', JSON_ARRAY(),
             'skills', JSON_ARRAY()
         ),
         SHA2('application-schema-snapshot', 256),
         '2026-01-03 00:00:00.000');

    INSERT INTO application_event_record
        (id, application_id, action, before_status, after_status,
         before_version, after_version, principal_type, principal_id,
         reason, occurred_at, trace_id)
    VALUES
        (98961, 98951, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
         'USER', 98901, NULL, '2026-01-03 00:00:00.000',
         'schema-valid-submit');

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO application_event_record
            (id, application_id, action, before_status, after_status,
             before_version, after_version, principal_type, principal_id,
             reason, occurred_at, trace_id)
        VALUES
            (98962, 98951, 'START_SCREENING', 'SUBMITTED', 'SCREENING',
             0, 1, 'USER', 98901, NULL, '2026-01-03 01:00:00.000',
             'schema-invalid-actor');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid application event actor was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO application_event_record
            (id, application_id, action, before_status, after_status,
             before_version, after_version, principal_type, principal_id,
             reason, occurred_at, trace_id)
        VALUES
            (98963, 98951, 'REJECT', 'OFFER', 'REJECTED',
             0, 1, 'ENTERPRISE', 98921, '错误拒绝路径',
             '2026-01-03 01:00:00.000', 'schema-invalid-transition');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid application transition was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE application_resume_snapshot
        SET applicant_name = '试图修改'
        WHERE application_id = 98951;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'application snapshot update was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        DELETE FROM application_event_record WHERE id = 98961;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'application event delete was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        DELETE FROM job_application WHERE id = 98951;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'application with facts was deleted';
    END IF;

    DELETE FROM applicant_resume WHERE id = 98941;
    SELECT COUNT(*)
    INTO observed_count
    FROM job_application
    WHERE id = 98951 AND source_resume_id IS NULL;
    IF observed_count <> 1 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'source resume deletion did not set null';
    END IF;

    SELECT COUNT(*)
    INTO observed_count
    FROM application_resume_snapshot
    WHERE application_id = 98951;
    IF observed_count <> 1 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'source resume deletion removed snapshot';
    END IF;
END$$

DELIMITER ;

CALL assert_application_equals(
    'application tables',
    3,
    (
        SELECT COUNT(*)
        FROM information_schema.tables
        WHERE table_schema = DATABASE()
          AND table_name IN (
              'job_application',
              'application_resume_snapshot',
              'application_event_record'
          )
    )
);

CALL assert_application_equals(
    'application columns',
    16,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'job_application'
    )
);

CALL assert_application_equals(
    'snapshot columns',
    13,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'application_resume_snapshot'
    )
);

CALL assert_application_equals(
    'event columns',
    12,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'application_event_record'
    )
);

CALL assert_application_equals(
    'application foreign keys',
    6,
    (
        SELECT COUNT(*)
        FROM information_schema.referential_constraints
        WHERE constraint_schema = DATABASE()
          AND constraint_name IN (
              'fk_application_applicant',
              'fk_application_company',
              'fk_application_job',
              'fk_application_source_resume',
              'fk_application_snapshot_application',
              'fk_application_event_application'
          )
    )
);

CALL assert_application_equals(
    'application checks',
    29,
    (
        SELECT COUNT(*)
        FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name IN (
              'job_application',
              'application_resume_snapshot',
              'application_event_record'
          )
          AND constraint_type = 'CHECK'
    )
);

CALL assert_application_equals(
    'application unique constraints',
    3,
    (
        SELECT COUNT(DISTINCT index_name)
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND (
              (table_name = 'job_application'
               AND index_name IN (
                   'uk_application_applicant_job',
                   'uk_application_idempotency'
               ))
              OR
              (table_name = 'application_event_record'
               AND index_name = 'uk_application_event_version')
          )
    )
);

CALL assert_application_equals(
    'application query indexes',
    7,
    (
        SELECT COUNT(DISTINCT CONCAT(table_name, '.', index_name))
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND (
              (table_name = 'job_application'
               AND index_name IN (
                   'idx_application_applicant_updated',
                   'idx_application_applicant_status',
                   'idx_application_company_submitted',
                   'idx_application_company_status',
                   'idx_application_company_job_status'
               ))
              OR
              (table_name = 'application_event_record'
               AND index_name IN (
                   'idx_application_event_time',
                   'idx_application_event_operator'
               ))
          )
    )
);

CALL assert_application_equals(
    'application immutable triggers',
    4,
    (
        SELECT COUNT(*)
        FROM information_schema.triggers
        WHERE trigger_schema = DATABASE()
          AND trigger_name IN (
              'trg_application_snapshot_no_update',
              'trg_application_snapshot_no_delete',
              'trg_application_event_no_update',
              'trg_application_event_no_delete'
          )
    )
);

START TRANSACTION;
CALL verify_application_constraints();
ROLLBACK;

DROP PROCEDURE verify_application_constraints;
DROP PROCEDURE assert_application_equals;

SELECT 'APPLICATION_SCHEMA_VERIFICATION=PASS' AS result;
