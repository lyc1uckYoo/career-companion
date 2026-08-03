-- TASK-0029A deterministic verification.
-- Preconditions: V001..V008 have been applied to a disposable database.

DELIMITER $$

DROP PROCEDURE IF EXISTS assert_notification_capacity_equals$$
CREATE PROCEDURE assert_notification_capacity_equals(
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

DROP PROCEDURE IF EXISTS verify_notification_content_capacity$$
CREATE PROCEDURE verify_notification_content_capacity()
BEGIN
    DECLARE rejected BOOLEAN DEFAULT FALSE;
    DECLARE supplementary_character VARCHAR(1)
        CHARACTER SET utf8mb4;
    DECLARE maximum_content VARCHAR(2000)
        CHARACTER SET utf8mb4;

    SET supplementary_character = CONVERT(0xF09F9880 USING utf8mb4);
    SET maximum_content = REPEAT(supplementary_character, 2000);

    CALL assert_notification_capacity_equals(
        'notification content column capacity',
        2000,
        (
            SELECT character_maximum_length
            FROM information_schema.columns
            WHERE table_schema = DATABASE()
              AND table_name = 'notification'
              AND column_name = 'content'
        )
    );
    CALL assert_notification_capacity_equals(
        'notification content check capacity',
        1,
        (
            SELECT COUNT(*)
            FROM information_schema.check_constraints
            WHERE constraint_schema = DATABASE()
              AND constraint_name = 'chk_notification_content'
              AND UPPER(check_clause) LIKE '%BETWEEN 1 AND 2000%'
        )
    );

    INSERT INTO notification
        (id, recipient_type, recipient_id, category, type, source_type,
         source_id, source_version, dedupe_key, title, content, action_kind,
         action_resource_id, created_at)
    VALUES
        (58991, 'USER', 58901, 'INTERVIEW', 'INTERVIEW_SCHEDULED',
         'INTERVIEW_EVENT', 58971, 0,
         SHA2(
             'USER:58901:INTERVIEW_SCHEDULED:INTERVIEW_EVENT:58971:0',
             256
         ),
         '最大业务通知', maximum_content, 'INTERVIEW_DETAIL', 58961,
         '2026-01-03 04:00:00.000'),
        (58992, 'ENTERPRISE', 58902, 'SYSTEM', 'SYSTEM_ANNOUNCEMENT',
         'SYSTEM_ANNOUNCEMENT', 58981, 1,
         SHA2(
             'ENTERPRISE:58902:SYSTEM_ANNOUNCEMENT:'
             'SYSTEM_ANNOUNCEMENT:58981:1',
             256
         ),
         '最大系统公告通知', maximum_content, 'NONE', NULL,
         '2026-01-03 04:00:00.000');

    CALL assert_notification_capacity_equals(
        'maximum content rows',
        2,
        (
            SELECT COUNT(*)
            FROM notification
            WHERE id IN (58991, 58992)
              AND CHAR_LENGTH(content) = 2000
              AND OCTET_LENGTH(content) = 8000
        )
    );

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO notification
            (id, recipient_type, recipient_id, category, type, source_type,
             source_id, source_version, dedupe_key, title, content,
             action_kind, action_resource_id, created_at)
        VALUES
            (58993, 'USER', 58901, 'INTERVIEW', 'INTERVIEW_SCHEDULED',
             'INTERVIEW_EVENT', 58972, 0,
             SHA2(
                 'USER:58901:INTERVIEW_SCHEDULED:INTERVIEW_EVENT:58972:0',
                 256
             ),
             '超界业务通知',
             REPEAT(supplementary_character, 2001),
             'INTERVIEW_DETAIL', 58962,
             '2026-01-03 04:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = '2001-code-point notification was accepted';
    END IF;
END$$

START TRANSACTION$$
CALL verify_notification_content_capacity()$$
ROLLBACK$$

DROP PROCEDURE verify_notification_content_capacity$$
DROP PROCEDURE assert_notification_capacity_equals$$

DELIMITER ;

SELECT 'NOTIFICATION_CONTENT_CAPACITY_VERIFICATION=PASS' AS result;
