-- TASK-0010 deterministic verification.
-- Preconditions: V001, V002 and V003 have been applied to the selected disposable database.

DELIMITER $$

DROP PROCEDURE IF EXISTS assert_resume_equals$$
CREATE PROCEDURE assert_resume_equals(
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

DROP PROCEDURE IF EXISTS verify_resume_constraints$$
CREATE PROCEDURE verify_resume_constraints()
BEGIN
    DECLARE rejected BOOLEAN DEFAULT FALSE;

    INSERT INTO applicant_account
        (id, username, password_hash, password_algorithm, nickname, status)
    VALUES
        (9201, 'resume-schema-test',
         '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
         'BCRYPT', '简历结构测试', 'ACTIVE');

    INSERT INTO applicant_resume
        (id, applicant_id, title, status, is_default, template_code,
         name, phone, email, completeness, version)
    VALUES
        (92001, 9201, '默认简历', 'ACTIVE', 1, 'BASIC_01',
         '测试用户', '13800009201', 'resume-schema@example.test', 60, 0),
        (92002, 9201, '草稿简历', 'DRAFT', 0, 'BUSINESS_01',
         '测试用户', '13800009201', 'resume-schema@example.test', 30, 0);

    INSERT INTO resume_education
        (resume_id, school_name, major_name, degree, start_month, end_month,
         is_current, description, sort_order)
    VALUES
        (92001, '测试大学', '计算机', '本科', '2020-09', '2024-06',
         0, NULL, 0);

    INSERT INTO resume_experience
        (resume_id, company_name, position, employment_type, start_month,
         end_month, is_current, description, sort_order)
    VALUES
        (92001, '测试公司', '开发工程师', 'FULL_TIME', '2024-07',
         NULL, 1, NULL, 0);

    INSERT INTO resume_skill
        (resume_id, skill_name, sort_order)
    VALUES
        (92001, 'Java', 0);

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE applicant_resume
        SET status = 'ACTIVE',
            is_default = 1
        WHERE id = 92002;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'second default resume was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE applicant_resume
        SET status = 'DRAFT'
        WHERE id = 92001;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'default draft resume was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO resume_skill
            (resume_id, skill_name, sort_order)
        VALUES
            (92999, 'Orphan', 0);
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'orphan resume child was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO resume_experience
            (resume_id, company_name, position, employment_type, start_month,
             end_month, is_current, sort_order)
        VALUES
            (92002, '测试公司', '开发工程师', 'FULL_TIME', '2025-12',
             '2025-01', 0, 0);
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid resume period was accepted';
    END IF;

    DELETE FROM applicant_resume WHERE id = 92001;

    CALL assert_resume_equals(
        'education cascade count',
        0,
        (SELECT COUNT(*) FROM resume_education WHERE resume_id = 92001)
    );
    CALL assert_resume_equals(
        'experience cascade count',
        0,
        (SELECT COUNT(*) FROM resume_experience WHERE resume_id = 92001)
    );
    CALL assert_resume_equals(
        'skill cascade count',
        0,
        (SELECT COUNT(*) FROM resume_skill WHERE resume_id = 92001)
    );

    DELETE FROM applicant_resume WHERE id = 92002;
    DELETE FROM applicant_account WHERE id = 9201;
END$$

DELIMITER ;

SET @resume_table_count = (
    SELECT COUNT(*)
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name IN (
          'applicant_resume',
          'resume_education',
          'resume_experience',
          'resume_skill'
      )
);
CALL assert_resume_equals('resume aggregate table count', 4, @resume_table_count);

SET @resume_fk_count = (
    SELECT COUNT(*)
    FROM information_schema.referential_constraints
    WHERE constraint_schema = DATABASE()
      AND table_name IN (
          'applicant_resume',
          'resume_education',
          'resume_experience',
          'resume_skill'
      )
);
CALL assert_resume_equals('resume FK count', 4, @resume_fk_count);

SET @resume_child_cascade_fk_count = (
    SELECT COUNT(*)
    FROM information_schema.referential_constraints
    WHERE constraint_schema = DATABASE()
      AND table_name IN (
          'resume_education',
          'resume_experience',
          'resume_skill'
      )
      AND delete_rule = 'CASCADE'
);
CALL assert_resume_equals(
    'resume child cascade FK count',
    3,
    @resume_child_cascade_fk_count
);

SET @resume_account_restrict_fk_count = (
    SELECT COUNT(*)
    FROM information_schema.referential_constraints
    WHERE constraint_schema = DATABASE()
      AND table_name = 'applicant_resume'
      AND referenced_table_name = 'applicant_account'
      AND delete_rule = 'RESTRICT'
);
CALL assert_resume_equals(
    'resume account restrict FK count',
    1,
    @resume_account_restrict_fk_count
);

SET @resume_generated_column_count = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'applicant_resume'
      AND column_name = 'default_applicant_id'
      AND extra LIKE '%STORED GENERATED%'
);
CALL assert_resume_equals('resume generated default column', 1, @resume_generated_column_count);

SET @resume_default_unique_count = (
    SELECT COUNT(*)
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'applicant_resume'
      AND index_name = 'uk_resume_single_default'
      AND non_unique = 0
);
CALL assert_resume_equals('resume default unique index', 1, @resume_default_unique_count);

SET @resume_required_index_count = (
    SELECT COUNT(DISTINCT index_name)
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND index_name IN (
          'idx_resume_applicant_list',
          'idx_resume_applicant_owner',
          'idx_resume_applicant_status',
          'idx_resume_education_order',
          'idx_resume_experience_order',
          'idx_resume_skill_order'
      )
);
CALL assert_resume_equals('resume required indexes', 6, @resume_required_index_count);

CALL verify_resume_constraints();

DROP PROCEDURE verify_resume_constraints;
DROP PROCEDURE assert_resume_equals;

SELECT 'APPLICANT_RESUME_SCHEMA_VERIFICATION=PASS' AS result;
