-- TASK-0013 deterministic verification.
-- Preconditions: V001..V004 have been applied to the selected disposable database.

DELIMITER $$

DROP PROCEDURE IF EXISTS assert_enterprise_equals$$
CREATE PROCEDURE assert_enterprise_equals(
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

DROP PROCEDURE IF EXISTS verify_enterprise_constraints$$
CREATE PROCEDURE verify_enterprise_constraints()
BEGIN
    DECLARE rejected BOOLEAN DEFAULT FALSE;

    INSERT INTO admin_account
        (id, username, password_hash, password_algorithm, nickname,
         role_code, status)
    VALUES
        (9901, 'enterprise-schema-admin',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', '企业结构测试管理员', 'ADMIN', 'ACTIVE');

    INSERT INTO company
        (id, name, industry, city, scale_code, review_status, submitted_at)
    VALUES
        (99101, '结构测试企业一', '互联网', '上海', 3,
         'PENDING_REVIEW', '2026-01-01 00:00:00.000'),
        (99102, '结构测试企业二', '企业服务', '杭州', 2,
         'APPROVED', '2026-01-01 00:00:00.000');

    INSERT INTO enterprise_account
        (id, username, password_hash, password_algorithm, company_id, status)
    VALUES
        (9901, 'enterprise-schema-one',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', 99101, 'PENDING_REVIEW'),
        (9902, 'enterprise-schema-two',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', 99102, 'ACTIVE');

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO enterprise_account
            (id, username, password_hash, password_algorithm, company_id, status)
        VALUES
            (9903, 'enterprise-schema-duplicate',
             '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
             'BCRYPT', 99101, 'PENDING_REVIEW');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'duplicate Company ownership was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO enterprise_account
            (id, username, password_hash, password_algorithm, company_id, status)
        VALUES
            (9904, 'enterprise-schema-orphan',
             '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
             'BCRYPT', 99999, 'PENDING_REVIEW');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'orphan Company ownership was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO enterprise_account
            (id, username, password_hash, password_algorithm, company_id, status)
        VALUES
            (9905, 'enterprise-schema-null',
             '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
             'BCRYPT', NULL, 'PENDING_REVIEW');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'NULL Company ownership was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO company
            (id, name, review_status, submitted_at)
        VALUES
            (99103, '资料不完整企业', 'PENDING_REVIEW',
             '2026-01-01 00:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'incomplete pending Company was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO enterprise_review_record
            (id, company_id, submitted_profile_version, before_status,
             after_status, decision, reason, reviewer_principal_type,
             reviewer_principal_id, trace_id, reviewed_at)
        VALUES
            (99201, 99101, 0, 'PENDING_REVIEW', 'APPROVED',
             'REJECT', NULL, 'ADMIN', 9901, 'schema-invalid',
             '2026-01-01 01:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid review result combination was accepted';
    END IF;

    INSERT INTO enterprise_review_record
        (id, company_id, submitted_profile_version, before_status,
         after_status, decision, reason, reviewer_principal_type,
         reviewer_principal_id, trace_id, reviewed_at)
    VALUES
        (99202, 99101, 0, 'PENDING_REVIEW', 'REJECTED',
         'REJECT', '资料需要补充后重新提交', 'ADMIN', 9901, 'schema-valid',
         '2026-01-01 01:00:00.000');

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE enterprise_review_record
        SET reason = '试图修改'
        WHERE id = 99202;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'review record update was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        DELETE FROM enterprise_review_record
        WHERE id = 99202;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'review record delete was accepted';
    END IF;
END$$

DELIMITER ;

CALL assert_enterprise_equals(
    'enterprise tables',
    2,
    (
        SELECT COUNT(*)
        FROM information_schema.tables
        WHERE table_schema = DATABASE()
          AND table_name IN ('company', 'enterprise_review_record')
    )
);

CALL assert_enterprise_equals(
    'company columns',
    15,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'company'
    )
);

CALL assert_enterprise_equals(
    'review columns',
    11,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'enterprise_review_record'
    )
);

CALL assert_enterprise_equals(
    'mandatory Company ownership',
    1,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'enterprise_account'
          AND column_name = 'company_id'
          AND is_nullable = 'NO'
    )
);

CALL assert_enterprise_equals(
    'Company ownership unique key',
    1,
    (
        SELECT COUNT(*)
        FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name = 'enterprise_account'
          AND constraint_name = 'uk_enterprise_company'
          AND constraint_type = 'UNIQUE'
    )
);

CALL assert_enterprise_equals(
    'enterprise review foreign keys',
    3,
    (
        SELECT COUNT(*)
        FROM information_schema.referential_constraints
        WHERE constraint_schema = DATABASE()
          AND constraint_name IN (
              'fk_enterprise_company',
              'fk_enterprise_review_company',
              'fk_enterprise_review_admin'
          )
    )
);

CALL assert_enterprise_equals(
    'enterprise review checks',
    18,
    (
        SELECT COUNT(*)
        FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name IN ('company', 'enterprise_review_record')
          AND constraint_type = 'CHECK'
    )
);

CALL assert_enterprise_equals(
    'review query indexes',
    2,
    (
        SELECT COUNT(DISTINCT index_name)
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'enterprise_review_record'
          AND index_name IN (
              'idx_enterprise_review_company_time',
              'idx_enterprise_review_reviewer_time'
          )
    )
);

START TRANSACTION;
CALL verify_enterprise_constraints();
ROLLBACK;

DROP PROCEDURE verify_enterprise_constraints;
DROP PROCEDURE assert_enterprise_equals;

SELECT 'ENTERPRISE_REVIEW_SCHEMA_VERIFICATION=PASS' AS result;
