-- TASK-0005 deterministic verification for MySQL 8.0.
-- Run only after V001 and the demo data script in a dedicated test database.

DELIMITER $$

DROP PROCEDURE IF EXISTS assert_identity_equals$$
CREATE PROCEDURE assert_identity_equals(
    IN assertion_name VARCHAR(128),
    IN expected_value BIGINT,
    IN actual_value BIGINT
)
BEGIN
    DECLARE failure_message VARCHAR(128);

    IF NOT (actual_value <=> expected_value) THEN
        SET failure_message = CONCAT(
            assertion_name, ': expected=', expected_value, ', actual=', actual_value
        );
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = failure_message;
    END IF;
END$$

DROP PROCEDURE IF EXISTS verify_identity_constraints$$
CREATE PROCEDURE verify_identity_constraints()
BEGIN
    DECLARE rejected BOOLEAN DEFAULT FALSE;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO applicant_account
            (username, password_hash, password_algorithm, nickname, status)
        VALUES
            ('invalid-status',
             '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
             'BCRYPT', '非法状态', 'UNKNOWN');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid applicant status was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO admin_account
            (username, password_hash, password_algorithm, nickname, role_code, status)
        VALUES
            ('invalid-role',
             '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
             'BCRYPT', '非法角色', 'ROOT', 'ACTIVE');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid admin role was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO enterprise_account
            (username, password_hash, password_algorithm, status)
        VALUES
            ('invalid-password', 'plaintext', 'BCRYPT', 'ACTIVE');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid BCrypt shape was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO applicant_account
            (username, password_hash, password_algorithm, nickname, status)
        VALUES
            ('invalid-algorithm',
             '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
             'PLAINTEXT', '非法算法', 'ACTIVE');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid password algorithm was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO legacy_identity_mapping
            (source_system, source_table, source_id, principal_type, principal_id,
             migration_status, credential_state)
        VALUES
            ('RAGENT', 't_user', 999001, 'GUEST', 999001, 'PENDING', 'RESET_REQUIRED');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid principal type was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO legacy_identity_mapping
            (source_system, source_table, source_id, principal_type, principal_id,
             migration_status, credential_state)
        VALUES
            ('RAGENT', 't_user', 999002, 'USER', 999002, 'PENDING', 'BCRYPT');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Ragent plaintext credential bypass was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO applicant_account
            (username, password_hash, password_algorithm, nickname, status)
        VALUES
            ('demo',
             '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
             'BCRYPT', '重复账号', 'ACTIVE');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'duplicate applicant username was accepted';
    END IF;
END$$

DELIMITER ;

SET @identity_table_count = (
    SELECT COUNT(*)
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name IN (
          'applicant_account',
          'enterprise_account',
          'admin_account',
          'legacy_identity_mapping'
      )
);
CALL assert_identity_equals('identity table count', 4, @identity_table_count);

SET @applicant_count = (SELECT COUNT(*) FROM applicant_account WHERE username = 'demo');
SET @enterprise_count = (SELECT COUNT(*) FROM enterprise_account WHERE username = 'demo');
SET @admin_count = (SELECT COUNT(*) FROM admin_account WHERE username = 'demo');
SET @mapping_count = (SELECT COUNT(*) FROM legacy_identity_mapping);

CALL assert_identity_equals('demo applicant count', 1, @applicant_count);
CALL assert_identity_equals('demo enterprise count', 1, @enterprise_count);
CALL assert_identity_equals('demo admin count', 1, @admin_count);
CALL assert_identity_equals('legacy mapping count', 3, @mapping_count);

SET @orphan_mapping_count = (
    SELECT COUNT(*)
    FROM legacy_identity_mapping mapping
    LEFT JOIN (
        SELECT 'USER' AS principal_type, id AS principal_id FROM applicant_account
        UNION ALL
        SELECT 'ENTERPRISE', id FROM enterprise_account
        UNION ALL
        SELECT 'ADMIN', id FROM admin_account
    ) principal
      ON principal.principal_type = mapping.principal_type
     AND principal.principal_id = mapping.principal_id
    WHERE principal.principal_id IS NULL
);
CALL assert_identity_equals('orphan legacy mapping count', 0, @orphan_mapping_count);

CALL verify_identity_constraints();

DROP PROCEDURE verify_identity_constraints;
DROP PROCEDURE assert_identity_equals;

SELECT 'IDENTITY_SCHEMA_VERIFICATION=PASS' AS result;
