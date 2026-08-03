-- TASK-0018 deterministic verification.
-- Preconditions: V001..V005 have been applied to the selected disposable database.

DELIMITER $$

DROP PROCEDURE IF EXISTS assert_job_equals$$
CREATE PROCEDURE assert_job_equals(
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

DROP PROCEDURE IF EXISTS verify_job_constraints$$
CREATE PROCEDURE verify_job_constraints()
BEGIN
    DECLARE rejected BOOLEAN DEFAULT FALSE;

    INSERT INTO admin_account
        (id, username, password_hash, password_algorithm, nickname,
         role_code, status)
    VALUES
        (98901, 'job-schema-admin',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', '职位结构测试管理员', 'ADMIN', 'ACTIVE');

    INSERT INTO company
        (id, name, industry, city, scale_code, review_status, submitted_at)
    VALUES
        (98911, '职位结构测试企业', '互联网', '杭州', 3,
         'APPROVED', '2026-01-01 00:00:00.000');

    INSERT INTO enterprise_account
        (id, username, password_hash, password_algorithm, company_id, status)
    VALUES
        (98921, 'job-schema-owner',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', 98911, 'ACTIVE');

    INSERT INTO job_position
        (id, company_id, title, employment_type, city,
         salary_min, salary_max, experience_level, education_level,
         description, requirements, lifecycle_status)
    VALUES
        (98931, 98911, '结构测试职位', 'FULL_TIME', '杭州',
         10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
         '用于验证职位结构约束和不可变事件。',
         '熟悉Java、数据库和自动化测试。',
         'DRAFT');

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_position
            (id, company_id, title, employment_type, city,
             salary_min, salary_max, experience_level, education_level,
             description, requirements, lifecycle_status, version,
             content_version, approved_content_version, published_at)
        VALUES
            (98932, 98911, '错误版本职位', 'FULL_TIME', '杭州',
             10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
             '用于验证错误发布版本会被数据库拒绝。',
             '熟悉Java、数据库和自动化测试。',
             'PUBLISHED', 1, 1, 0, '2026-01-01 01:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid published content version was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_position
            (id, company_id, title, employment_type, city,
             salary_min, salary_max, experience_level, education_level,
             description, requirements, lifecycle_status, version,
             content_version, approved_content_version, published_at,
             offline_at)
        VALUES
            (98934, 98911, '错误下线版本职位', 'FULL_TIME', '杭州',
             10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
             '用于验证下线职位只能保留当前批准内容版本。',
             '熟悉Java、数据库和自动化测试。',
             'OFFLINE', 2, 1, 0, '2026-01-01 01:00:00.000',
             '2026-01-02 01:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid offline content version was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_position
            (id, company_id, title, salary_min, salary_max)
        VALUES
            (98933, 98911, '错误薪资职位', 20000, 10000);
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid salary range was accepted';
    END IF;

    INSERT INTO job_position_tag
        (job_id, normalized_value, display_value, sort_order)
    VALUES
        (98931, 'java', 'Java', 0);

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_position_tag
            (job_id, normalized_value, display_value, sort_order)
        VALUES
            (98931, 'java', 'JAVA', 1);
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'duplicate normalized tag was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_position_tag
            (job_id, normalized_value, display_value, sort_order)
        VALUES
            (98931, 'mysql', 'MySQL', 10);
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'tag order above nine was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_position_tag
            (job_id, normalized_value, display_value, sort_order)
        VALUES
            (98931, 'Java', 'Java', 1);
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'non-lowercase normalized tag was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_event_record
            (id, job_id, event_type, before_status, after_status,
             job_version_before, job_version_after, content_version, reason,
             operator_principal_type, operator_principal_id, trace_id,
             occurred_at)
        VALUES
            (98941, 98931, 'APPROVE', 'DRAFT', 'PUBLISHED',
             0, 1, 0, NULL, 'ADMIN', 98901, 'schema-invalid-transition',
             '2026-01-01 01:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid job transition event was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO job_event_record
            (id, job_id, event_type, before_status, after_status,
             job_version_before, job_version_after, content_version, reason,
             operator_principal_type, operator_principal_id, trace_id,
             occurred_at)
        VALUES
            (98943, 98931, 'CREATE', NULL, 'DRAFT',
             NULL, 0, 0, NULL, 'ADMIN', 98901, 'schema-invalid-actor',
             '2026-01-01 00:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid job event actor was accepted';
    END IF;

    INSERT INTO job_event_record
        (id, job_id, event_type, before_status, after_status,
         job_version_before, job_version_after, content_version, reason,
         operator_principal_type, operator_principal_id, trace_id,
         occurred_at)
    VALUES
        (98942, 98931, 'CREATE', NULL, 'DRAFT',
         NULL, 0, 0, NULL, 'ENTERPRISE', 98921, 'schema-valid-create',
         '2026-01-01 00:00:00.000');

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE job_event_record
        SET reason = '试图修改'
        WHERE id = 98942;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'job event update was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        DELETE FROM job_event_record
        WHERE id = 98942;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'job event delete was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        DELETE FROM company
        WHERE id = 98911;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Company with a Job was deleted';
    END IF;
END$$

DELIMITER ;

CALL assert_job_equals(
    'job tables',
    3,
    (
        SELECT COUNT(*)
        FROM information_schema.tables
        WHERE table_schema = DATABASE()
          AND table_name IN (
              'job_position',
              'job_position_tag',
              'job_event_record'
          )
    )
);

CALL assert_job_equals(
    'job columns',
    27,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'job_position'
    )
);

CALL assert_job_equals(
    'tag columns',
    4,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'job_position_tag'
    )
);

CALL assert_job_equals(
    'event columns',
    13,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'job_event_record'
    )
);

CALL assert_job_equals(
    'job foreign keys',
    3,
    (
        SELECT COUNT(*)
        FROM information_schema.referential_constraints
        WHERE constraint_schema = DATABASE()
          AND constraint_name IN (
              'fk_job_position_company',
              'fk_job_position_tag_job',
              'fk_job_event_job'
          )
    )
);

CALL assert_job_equals(
    'job checks',
    29,
    (
        SELECT COUNT(*)
        FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name IN (
              'job_position',
              'job_position_tag',
              'job_event_record'
          )
          AND constraint_type = 'CHECK'
    )
);

CALL assert_job_equals(
    'job query indexes',
    6,
    (
        SELECT COUNT(DISTINCT index_name)
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'job_position'
          AND index_name IN (
              'idx_job_company_status_updated',
              'idx_job_status_city_published',
              'idx_job_status_expiry_published',
              'idx_job_status_employment_published',
              'idx_job_status_education_published',
              'idx_job_status_salary'
          )
    )
);

CALL assert_job_equals(
    'tag reverse index',
    1,
    (
        SELECT COUNT(DISTINCT index_name)
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'job_position_tag'
          AND index_name = 'idx_job_tag_value'
    )
);

CALL assert_job_equals(
    'event query indexes',
    2,
    (
        SELECT COUNT(DISTINCT index_name)
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'job_event_record'
          AND index_name IN (
              'idx_job_event_job_time',
              'idx_job_event_operator_time'
          )
    )
);

CALL assert_job_equals(
    'event immutable triggers',
    2,
    (
        SELECT COUNT(*)
        FROM information_schema.triggers
        WHERE trigger_schema = DATABASE()
          AND trigger_name IN (
              'trg_job_event_record_no_update',
              'trg_job_event_record_no_delete'
          )
    )
);

START TRANSACTION;
CALL verify_job_constraints();
ROLLBACK;

DROP PROCEDURE verify_job_constraints;
DROP PROCEDURE assert_job_equals;

SELECT 'JOB_POSITION_SCHEMA_VERIFICATION=PASS' AS result;
