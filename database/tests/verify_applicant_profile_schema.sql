-- TASK-0009 deterministic verification.
-- Preconditions: V001 and V002 have been applied to the selected disposable database.

DELIMITER $$

DROP PROCEDURE IF EXISTS assert_profile_equals$$
CREATE PROCEDURE assert_profile_equals(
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

DROP PROCEDURE IF EXISTS verify_profile_constraints$$
CREATE PROCEDURE verify_profile_constraints()
BEGIN
    DECLARE rejected BOOLEAN DEFAULT FALSE;

    INSERT INTO applicant_account
        (id, username, password_hash, password_algorithm, nickname, status)
    VALUES
        (9101, 'profile-schema-test',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', '资料结构测试', 'ACTIVE');

    INSERT INTO applicant_profile
        (applicant_id, gender, education_level, graduation_year, version)
    VALUES
        (9101, 'UNSPECIFIED', 'BACHELOR', 2026, 1);

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO applicant_profile
            (applicant_id, gender, version)
        VALUES
            (9199, 'UNSPECIFIED', 1);
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'orphan applicant profile was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE applicant_profile
        SET gender = 'UNKNOWN'
        WHERE applicant_id = 9101;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid profile gender was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE applicant_profile
        SET graduation_year = 1899
        WHERE applicant_id = 9101;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid graduation year was accepted';
    END IF;

    DELETE FROM applicant_profile WHERE applicant_id = 9101;
    DELETE FROM applicant_account WHERE id = 9101;
END$$

DELIMITER ;

SET @profile_table_count = (
    SELECT COUNT(*)
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name = 'applicant_profile'
);
CALL assert_profile_equals('profile table count', 1, @profile_table_count);

SET @profile_primary_key_count = (
    SELECT COUNT(*)
    FROM information_schema.table_constraints
    WHERE table_schema = DATABASE()
      AND table_name = 'applicant_profile'
      AND constraint_type = 'PRIMARY KEY'
);
CALL assert_profile_equals('profile primary key count', 1, @profile_primary_key_count);

SET @profile_fk_count = (
    SELECT COUNT(*)
    FROM information_schema.referential_constraints
    WHERE constraint_schema = DATABASE()
      AND table_name = 'applicant_profile'
      AND referenced_table_name = 'applicant_account'
      AND delete_rule = 'CASCADE'
);
CALL assert_profile_equals('profile account FK count', 1, @profile_fk_count);

SET @profile_check_count = (
    SELECT COUNT(*)
    FROM information_schema.table_constraints
    WHERE table_schema = DATABASE()
      AND table_name = 'applicant_profile'
      AND constraint_type = 'CHECK'
);
CALL assert_profile_equals('profile check count', 3, @profile_check_count);

CALL verify_profile_constraints();

DROP PROCEDURE verify_profile_constraints;
DROP PROCEDURE assert_profile_equals;

SELECT 'APPLICANT_PROFILE_SCHEMA_VERIFICATION=PASS' AS result;
