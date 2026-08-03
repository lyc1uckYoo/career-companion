-- TASK-0028 deterministic verification.
-- Preconditions: V001..V007 and all demo scripts have been applied to a
-- disposable database.

DELIMITER $$

DROP PROCEDURE IF EXISTS assert_interview_notification_equals$$
CREATE PROCEDURE assert_interview_notification_equals(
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

DROP PROCEDURE IF EXISTS verify_interview_notification_constraints$$
CREATE PROCEDURE verify_interview_notification_constraints()
BEGIN
    DECLARE rejected BOOLEAN DEFAULT FALSE;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO interview_schedule
            (id, application_id, applicant_id, company_id, job_id, round_no,
             method, scheduled_start_at, duration_minutes, location_details,
             status, applicant_response, version, created_at, updated_at)
        VALUES
            (51999, 41003, 1013, 21002, 31003, 99,
             'ONLINE', '2099-01-01 09:00:00.000', 60, '重复有效排期',
             'SCHEDULED', 'PENDING', 0,
             '2026-01-01 00:00:00.000', '2026-01-01 00:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'duplicate active interview was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO interview_schedule
            (id, application_id, applicant_id, company_id, job_id, round_no,
             method, scheduled_start_at, duration_minutes, location_details,
             status, applicant_response, version, terminal_at,
             created_at, updated_at)
        VALUES
            (51998, 41003, 1013, 21002, 31003, 98,
             'ONLINE', '2026-01-10 09:00:00.000', 10, '非法时长',
             'COMPLETED', 'DECLINED', 0, '2026-01-10 10:00:00.000',
             '2026-01-01 00:00:00.000', '2026-01-10 10:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid interview snapshot was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO interview_event_record
            (id, interview_id, action, before_status, after_status,
             before_response, after_response, before_version, after_version,
             scheduled_start_at, duration_minutes, method, location_details,
             actor_type, actor_id, occurred_at, trace_id)
        VALUES
            (52999, 51004, 'CONFIRM', 'SCHEDULED', 'SCHEDULED',
             'PENDING', 'CONFIRMED', 1, 2,
             '2099-01-01 09:00:00.000', 60, 'ONLINE', '非法主体事件',
             'ENTERPRISE', 2002, '2026-01-01 00:00:00.000',
             'verify-invalid-interview-actor');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid interview event actor was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE interview_event_record
        SET reason = '试图修改'
        WHERE id = 52010;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'interview event update was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        DELETE FROM interview_event_record WHERE id = 52010;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'interview event delete was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO notification
            (id, recipient_type, recipient_id, category, type, source_type,
             source_id, source_version, dedupe_key, title, content,
             action_kind, action_resource_id, created_at)
        SELECT
            53999, recipient_type, recipient_id, category, type, source_type,
            source_id, source_version, dedupe_key, title, content,
            action_kind, action_resource_id, created_at
        FROM notification
        WHERE id = 53010;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'duplicate notification dedupe was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE notification
        SET title = '试图修改通知事实'
        WHERE id = 53010;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'notification fact update was accepted';
    END IF;

    UPDATE notification
    SET read_at = UTC_TIMESTAMP(3),
        archived_at = UTC_TIMESTAMP(3)
    WHERE id = 53010;
    UPDATE notification
    SET read_at = read_at
    WHERE id = 53010;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE notification
        SET read_at = TIMESTAMPADD(SECOND, 1, read_at)
        WHERE id = 53010;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'notification read timestamp was rewritten';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE notification
        SET archived_at = TIMESTAMPADD(SECOND, 1, archived_at)
        WHERE id = 53010;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'notification archive timestamp was rewritten';
    END IF;

    UPDATE notification
    SET withdrawn_at = UTC_TIMESTAMP(3)
    WHERE id = 53011;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE notification
        SET withdrawn_at = TIMESTAMPADD(SECOND, 1, withdrawn_at)
        WHERE id = 53011;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'notification withdrawal timestamp was rewritten';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        DELETE FROM notification WHERE id = 53010;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'notification delete was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO system_announcement
            (id, title, content, audience_type, target_principal_id, status,
             version, created_by, created_at, updated_at)
        VALUES
            (54999, '非法公告', '全体公告不能携带定向主体。',
             'ALL', 1013, 'DRAFT', 0, 3001,
             '2026-01-01 00:00:00.000', '2026-01-01 00:00:00.000');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid announcement audience was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        INSERT INTO system_announcement_event
            (id, announcement_id, action, before_status, after_status,
             before_version, after_version, content_hash, audience_type,
             target_principal_id, actor_type, actor_id, occurred_at, trace_id)
        VALUES
            (55999, 54003, 'UPDATE', 'PUBLISHED', 'DRAFT',
             2, 3, SHA2('invalid-transition', 256),
             'ENTERPRISE_ONE', 2002, 'ADMIN', 3001,
             '2026-01-01 00:00:00.000', 'verify-invalid-announcement');
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'invalid announcement event was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        UPDATE system_announcement_event
        SET reason = '试图修改'
        WHERE id = 55006;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'announcement event update was accepted';
    END IF;

    SET rejected = FALSE;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET rejected = TRUE;
        DELETE FROM system_announcement_event WHERE id = 55006;
    END;
    IF NOT rejected THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'announcement event delete was accepted';
    END IF;
END$$

DELIMITER ;

CALL assert_interview_notification_equals(
    'V007 tables',
    5,
    (
        SELECT COUNT(*)
        FROM information_schema.tables
        WHERE table_schema = DATABASE()
          AND table_name IN (
              'interview_schedule',
              'interview_event_record',
              'notification',
              'system_announcement',
              'system_announcement_event'
          )
    )
);

CALL assert_interview_notification_equals(
    'V007 columns',
    81,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name IN (
              'interview_schedule',
              'interview_event_record',
              'notification',
              'system_announcement',
              'system_announcement_event'
          )
    )
);

CALL assert_interview_notification_equals(
    'V007 foreign keys',
    8,
    (
        SELECT COUNT(*)
        FROM information_schema.referential_constraints
        WHERE constraint_schema = DATABASE()
          AND constraint_name IN (
              'fk_interview_application',
              'fk_interview_applicant',
              'fk_interview_company',
              'fk_interview_job',
              'fk_interview_event_interview',
              'fk_announcement_creator',
              'fk_announcement_event_announcement',
              'fk_announcement_event_actor'
          )
    )
);

CALL assert_interview_notification_equals(
    'V007 checks',
    43,
    (
        SELECT COUNT(*)
        FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name IN (
              'interview_schedule',
              'interview_event_record',
              'notification',
              'system_announcement',
              'system_announcement_event'
          )
          AND constraint_type = 'CHECK'
    )
);

CALL assert_interview_notification_equals(
    'V007 business unique indexes',
    5,
    (
        SELECT COUNT(DISTINCT CONCAT(table_name, '.', index_name))
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND (
              (
                  table_name = 'interview_schedule'
                  AND index_name IN (
                      'uk_interview_application_round',
                      'uk_interview_active_application'
                  )
              )
              OR (
                  table_name = 'interview_event_record'
                  AND index_name = 'uk_interview_event_version'
              )
              OR (
                  table_name = 'notification'
                  AND index_name = 'uk_notification_dedupe'
              )
              OR (
                  table_name = 'system_announcement_event'
                  AND index_name = 'uk_announcement_event_version'
              )
          )
    )
);

CALL assert_interview_notification_equals(
    'V007 query indexes',
    13,
    (
        SELECT COUNT(DISTINCT CONCAT(table_name, '.', index_name))
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND index_name IN (
              'idx_interview_applicant_time',
              'idx_interview_applicant_status',
              'idx_interview_company_time',
              'idx_interview_company_filter',
              'idx_interview_event_time',
              'idx_interview_event_actor',
              'idx_notification_recipient_list',
              'idx_notification_recipient_unread',
              'idx_notification_source',
              'idx_announcement_status_updated',
              'idx_announcement_audience_status',
              'idx_announcement_event_time',
              'idx_announcement_event_actor'
          )
    )
);

CALL assert_interview_notification_equals(
    'V007 triggers',
    6,
    (
        SELECT COUNT(*)
        FROM information_schema.triggers
        WHERE trigger_schema = DATABASE()
          AND trigger_name IN (
              'trg_interview_event_no_update',
              'trg_interview_event_no_delete',
              'trg_notification_guard_update',
              'trg_notification_no_delete',
              'trg_announcement_event_no_update',
              'trg_announcement_event_no_delete'
          )
    )
);

CALL assert_interview_notification_equals(
    'active interview generated column',
    1,
    (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'interview_schedule'
          AND column_name = 'active_application_id'
          AND extra LIKE '%STORED GENERATED%'
          AND generation_expression <> ''
    )
);

CALL assert_interview_notification_equals(
    'demo interviews',
    4,
    (
        SELECT COUNT(*)
        FROM interview_schedule
        WHERE id BETWEEN 51001 AND 51004
    )
);

CALL assert_interview_notification_equals(
    'demo interview events',
    10,
    (
        SELECT COUNT(*)
        FROM interview_event_record
        WHERE id BETWEEN 52001 AND 52010
    )
);

CALL assert_interview_notification_equals(
    'demo announcements',
    3,
    (
        SELECT COUNT(*)
        FROM system_announcement
        WHERE id BETWEEN 54001 AND 54003
    )
);

CALL assert_interview_notification_equals(
    'demo announcement events',
    6,
    (
        SELECT COUNT(*)
        FROM system_announcement_event
        WHERE id BETWEEN 55001 AND 55006
    )
);

CALL assert_interview_notification_equals(
    'demo notifications',
    12,
    (
        SELECT COUNT(*)
        FROM notification
        WHERE id BETWEEN 53001 AND 53012
    )
);

CALL assert_interview_notification_equals(
    'demo active interviews',
    1,
    (
        SELECT COUNT(*)
        FROM interview_schedule
        WHERE application_id = 41003
          AND status = 'SCHEDULED'
    )
);

CALL assert_interview_notification_equals(
    'demo interview statuses',
    4,
    (
        SELECT COUNT(DISTINCT status)
        FROM interview_schedule
        WHERE id BETWEEN 51001 AND 51004
    )
);

CALL assert_interview_notification_equals(
    'demo interview responses',
    3,
    (
        SELECT COUNT(DISTINCT applicant_response)
        FROM interview_schedule
        WHERE id BETWEEN 51001 AND 51004
    )
);

CALL assert_interview_notification_equals(
    'demo announcement statuses',
    3,
    (
        SELECT COUNT(DISTINCT status)
        FROM system_announcement
        WHERE id BETWEEN 54001 AND 54003
    )
);

CALL assert_interview_notification_equals(
    'demo notification dedupe',
    12,
    (
        SELECT COUNT(DISTINCT dedupe_key)
        FROM notification
        WHERE id BETWEEN 53001 AND 53012
    )
);

CALL assert_interview_notification_equals(
    'demo interview exact contract',
    4,
    (
        SELECT COUNT(*)
        FROM interview_schedule actual
        JOIN (
            SELECT
                51001 id, 41003 application_id, 1013 applicant_id,
                21002 company_id, 31003 job_id, 1 round_no,
                'ONLINE' method, 60 duration_minutes,
                'https://meet.example.test/demo-round-1' location_details,
                '第一轮技术面试' enterprise_note,
                'COMPLETED' status, 'CONFIRMED' applicant_response,
                2 version, 0 terminal_is_null
            UNION ALL
            SELECT
                51002, 41003, 1013, 21002, 31003, 2,
                'OFFLINE', 90, '杭州市西湖区示例路 28 号',
                '第二轮业务面试', 'CANCELLED', 'DECLINED', 2, 0
            UNION ALL
            SELECT
                51003, 41003, 1013, 21002, 31003, 3,
                'ONLINE', 60, '会议号 DEMO-NO-SHOW',
                NULL, 'NO_SHOW', 'PENDING', 1, 0
            UNION ALL
            SELECT
                51004, 41003, 1013, 21002, 31003, 4,
                'ONLINE', 60,
                'https://meet.example.test/demo-round-4-rescheduled',
                '第四轮终面', 'SCHEDULED', 'PENDING', 1, 1
        ) expected
          ON expected.id = actual.id
         AND expected.application_id = actual.application_id
         AND expected.applicant_id = actual.applicant_id
         AND expected.company_id = actual.company_id
         AND expected.job_id = actual.job_id
         AND expected.round_no = actual.round_no
         AND expected.method = actual.method
         AND expected.duration_minutes = actual.duration_minutes
         AND expected.location_details = actual.location_details
         AND expected.enterprise_note <=> actual.enterprise_note
         AND expected.status = actual.status
         AND expected.applicant_response = actual.applicant_response
         AND expected.version = actual.version
         AND expected.terminal_is_null = (actual.terminal_at IS NULL)
    )
);

CALL assert_interview_notification_equals(
    'demo interview event exact chain',
    10,
    (
        SELECT COUNT(*)
        FROM interview_event_record actual
        JOIN (
            SELECT
                52001 id, 51001 interview_id, 'SCHEDULE' action,
                NULL before_status, 'SCHEDULED' after_status,
                NULL before_response, 'PENDING' after_response,
                NULL before_version, 0 after_version,
                'ENTERPRISE' actor_type, 2002 actor_id, NULL reason,
                'demo-interview-51001-schedule' trace_id
            UNION ALL
            SELECT
                52002, 51001, 'CONFIRM', 'SCHEDULED', 'SCHEDULED',
                'PENDING', 'CONFIRMED', 0, 1,
                'USER', 1013, NULL, 'demo-interview-51001-confirm'
            UNION ALL
            SELECT
                52003, 51001, 'COMPLETE', 'SCHEDULED', 'COMPLETED',
                'CONFIRMED', 'CONFIRMED', 1, 2,
                'ENTERPRISE', 2002, NULL,
                'demo-interview-51001-complete'
            UNION ALL
            SELECT
                52004, 51002, 'SCHEDULE', NULL, 'SCHEDULED',
                NULL, 'PENDING', NULL, 0,
                'ENTERPRISE', 2002, NULL,
                'demo-interview-51002-schedule'
            UNION ALL
            SELECT
                52005, 51002, 'CONFIRM', 'SCHEDULED', 'SCHEDULED',
                'PENDING', 'CONFIRMED', 0, 1,
                'USER', 1013, NULL, 'demo-interview-51002-confirm'
            UNION ALL
            SELECT
                52006, 51002, 'DECLINE', 'SCHEDULED', 'CANCELLED',
                'CONFIRMED', 'DECLINED', 1, 2,
                'USER', 1013, '时间冲突',
                'demo-interview-51002-decline'
            UNION ALL
            SELECT
                52007, 51003, 'SCHEDULE', NULL, 'SCHEDULED',
                NULL, 'PENDING', NULL, 0,
                'ENTERPRISE', 2002, NULL,
                'demo-interview-51003-schedule'
            UNION ALL
            SELECT
                52008, 51003, 'MARK_NO_SHOW', 'SCHEDULED', 'NO_SHOW',
                'PENDING', 'PENDING', 0, 1,
                'ENTERPRISE', 2002, NULL,
                'demo-interview-51003-no-show'
            UNION ALL
            SELECT
                52009, 51004, 'SCHEDULE', NULL, 'SCHEDULED',
                NULL, 'PENDING', NULL, 0,
                'ENTERPRISE', 2002, NULL,
                'demo-interview-51004-schedule'
            UNION ALL
            SELECT
                52010, 51004, 'RESCHEDULE', 'SCHEDULED', 'SCHEDULED',
                'PENDING', 'PENDING', 0, 1,
                'ENTERPRISE', 2002, NULL,
                'demo-interview-51004-reschedule'
        ) expected
          ON expected.id = actual.id
         AND expected.interview_id = actual.interview_id
         AND expected.action = actual.action
         AND expected.before_status <=> actual.before_status
         AND expected.after_status = actual.after_status
         AND expected.before_response <=> actual.before_response
         AND expected.after_response = actual.after_response
         AND expected.before_version <=> actual.before_version
         AND expected.after_version = actual.after_version
         AND expected.actor_type = actual.actor_type
         AND expected.actor_id = actual.actor_id
         AND expected.reason <=> actual.reason
         AND expected.trace_id = actual.trace_id
    )
);

CALL assert_interview_notification_equals(
    'demo interview latest event snapshots',
    4,
    (
        SELECT COUNT(*)
        FROM interview_schedule interview
        JOIN interview_event_record event
          ON event.interview_id = interview.id
         AND event.after_version = interview.version
         AND event.after_status = interview.status
         AND event.after_response = interview.applicant_response
         AND event.scheduled_start_at = interview.scheduled_start_at
         AND event.duration_minutes = interview.duration_minutes
         AND event.method = interview.method
         AND event.location_details = interview.location_details
         AND event.enterprise_note <=> interview.enterprise_note
        WHERE interview.id BETWEEN 51001 AND 51004
    )
);

CALL assert_interview_notification_equals(
    'demo announcement exact contract',
    3,
    (
        SELECT COUNT(*)
        FROM system_announcement actual
        JOIN (
            SELECT
                54001 id, '演示草稿公告' title,
                '仅用于验证草稿状态和 CREATE 审计事件。' content,
                'ALL' audience_type, NULL target_principal_id,
                'DRAFT' status, 0 version, 3001 created_by
            UNION ALL
            SELECT
                54002, '演示已发布公告',
                '用于验证 USER 定向持久收件事实。',
                'USER_ONE', 1013, 'PUBLISHED', 1, 3001
            UNION ALL
            SELECT
                54003, '演示已撤回公告',
                '用于验证 ENTERPRISE 定向公告撤回。',
                'ENTERPRISE_ONE', 2002, 'WITHDRAWN', 2, 3001
        ) expected
          ON expected.id = actual.id
         AND expected.title = actual.title
         AND expected.content = actual.content
         AND expected.audience_type = actual.audience_type
         AND expected.target_principal_id <=> actual.target_principal_id
         AND expected.status = actual.status
         AND expected.version = actual.version
         AND expected.created_by = actual.created_by
    )
);

CALL assert_interview_notification_equals(
    'demo announcement event exact chain and hash',
    6,
    (
        SELECT COUNT(*)
        FROM system_announcement_event actual
        JOIN (
            SELECT
                55001 id, 54001 announcement_id, 'CREATE' action,
                NULL before_status, 'DRAFT' after_status,
                NULL before_version, 0 after_version,
                LOWER(SHA2(
                    '{"title":"演示草稿公告","content":"仅用于验证草稿状态和 CREATE 审计事件。","audienceType":"ALL","targetPrincipalId":null}',
                    256
                )) content_hash,
                'ALL' audience_type, NULL target_principal_id,
                NULL reason, 'demo-announcement-54001-create' trace_id
            UNION ALL
            SELECT
                55002, 54002, 'CREATE', NULL, 'DRAFT', NULL, 0,
                LOWER(SHA2(
                    '{"title":"演示已发布公告","content":"用于验证 USER 定向持久收件事实。","audienceType":"USER_ONE","targetPrincipalId":1013}',
                    256
                )),
                'USER_ONE', 1013, NULL,
                'demo-announcement-54002-create'
            UNION ALL
            SELECT
                55003, 54002, 'PUBLISH', 'DRAFT', 'PUBLISHED', 0, 1,
                LOWER(SHA2(
                    '{"title":"演示已发布公告","content":"用于验证 USER 定向持久收件事实。","audienceType":"USER_ONE","targetPrincipalId":1013}',
                    256
                )),
                'USER_ONE', 1013, NULL,
                'demo-announcement-54002-publish'
            UNION ALL
            SELECT
                55004, 54003, 'CREATE', NULL, 'DRAFT', NULL, 0,
                LOWER(SHA2(
                    '{"title":"演示已撤回公告","content":"用于验证 ENTERPRISE 定向公告撤回。","audienceType":"ENTERPRISE_ONE","targetPrincipalId":2002}',
                    256
                )),
                'ENTERPRISE_ONE', 2002, NULL,
                'demo-announcement-54003-create'
            UNION ALL
            SELECT
                55005, 54003, 'PUBLISH', 'DRAFT', 'PUBLISHED', 0, 1,
                LOWER(SHA2(
                    '{"title":"演示已撤回公告","content":"用于验证 ENTERPRISE 定向公告撤回。","audienceType":"ENTERPRISE_ONE","targetPrincipalId":2002}',
                    256
                )),
                'ENTERPRISE_ONE', 2002, NULL,
                'demo-announcement-54003-publish'
            UNION ALL
            SELECT
                55006, 54003, 'WITHDRAW', 'PUBLISHED', 'WITHDRAWN', 1, 2,
                LOWER(SHA2(
                    '{"title":"演示已撤回公告","content":"用于验证 ENTERPRISE 定向公告撤回。","audienceType":"ENTERPRISE_ONE","targetPrincipalId":2002}',
                    256
                )),
                'ENTERPRISE_ONE', 2002, '演示撤回',
                'demo-announcement-54003-withdraw'
        ) expected
          ON expected.id = actual.id
         AND expected.announcement_id = actual.announcement_id
         AND expected.action = actual.action
         AND expected.before_status <=> actual.before_status
         AND expected.after_status = actual.after_status
         AND expected.before_version <=> actual.before_version
         AND expected.after_version = actual.after_version
         AND expected.content_hash = actual.content_hash
         AND expected.audience_type = actual.audience_type
         AND expected.target_principal_id <=> actual.target_principal_id
         AND actual.actor_type = 'ADMIN'
         AND actual.actor_id = 3001
         AND expected.reason <=> actual.reason
         AND expected.trace_id = actual.trace_id
    )
);

CALL assert_interview_notification_equals(
    'demo notification exact content and dedupe',
    12,
    (
        SELECT COUNT(*)
        FROM notification actual
        JOIN (
            SELECT
                53001 id, 'USER' recipient_type, 1013 recipient_id,
                'INTERVIEW' category, 'INTERVIEW_SCHEDULED' type,
                'INTERVIEW_EVENT' source_type, 52001 source_id,
                0 source_version, '面试已安排' title,
                '第一轮面试安排已创建，请查看详情。' content,
                'INTERVIEW_DETAIL' action_kind, 51001 action_resource_id,
                1 read_is_set, 0 archived_is_set, 0 withdrawn_is_set
            UNION ALL
            SELECT
                53002, 'ENTERPRISE', 2002, 'INTERVIEW',
                'INTERVIEW_CONFIRMED', 'INTERVIEW_EVENT', 52002, 1,
                '求职者已确认面试', '求职者已确认第一轮面试。',
                'INTERVIEW_DETAIL', 51001, 0, 0, 0
            UNION ALL
            SELECT
                53003, 'USER', 1013, 'INTERVIEW',
                'INTERVIEW_COMPLETED', 'INTERVIEW_EVENT', 52003, 2,
                '面试已完成', '第一轮面试已标记完成。',
                'INTERVIEW_DETAIL', 51001, 0, 0, 0
            UNION ALL
            SELECT
                53004, 'USER', 1013, 'INTERVIEW',
                'INTERVIEW_SCHEDULED', 'INTERVIEW_EVENT', 52004, 0,
                '面试已安排', '第二轮面试安排已创建，请查看详情。',
                'INTERVIEW_DETAIL', 51002, 0, 0, 0
            UNION ALL
            SELECT
                53005, 'ENTERPRISE', 2002, 'INTERVIEW',
                'INTERVIEW_CONFIRMED', 'INTERVIEW_EVENT', 52005, 1,
                '求职者已确认面试', '求职者已确认第二轮面试。',
                'INTERVIEW_DETAIL', 51002, 0, 0, 0
            UNION ALL
            SELECT
                53006, 'ENTERPRISE', 2002, 'INTERVIEW',
                'INTERVIEW_DECLINED', 'INTERVIEW_EVENT', 52006, 2,
                '求职者已拒绝面试',
                '求职者已拒绝第二轮面试，请查看详情。',
                'INTERVIEW_DETAIL', 51002, 0, 0, 0
            UNION ALL
            SELECT
                53007, 'USER', 1013, 'INTERVIEW',
                'INTERVIEW_SCHEDULED', 'INTERVIEW_EVENT', 52007, 0,
                '面试已安排', '第三轮面试安排已创建，请查看详情。',
                'INTERVIEW_DETAIL', 51003, 0, 0, 0
            UNION ALL
            SELECT
                53008, 'USER', 1013, 'INTERVIEW',
                'INTERVIEW_NO_SHOW', 'INTERVIEW_EVENT', 52008, 1,
                '面试已标记缺席', '第三轮面试已标记缺席。',
                'INTERVIEW_DETAIL', 51003, 0, 0, 0
            UNION ALL
            SELECT
                53009, 'USER', 1013, 'INTERVIEW',
                'INTERVIEW_SCHEDULED', 'INTERVIEW_EVENT', 52009, 0,
                '面试已安排', '第四轮面试安排已创建，请查看详情。',
                'INTERVIEW_DETAIL', 51004, 0, 0, 0
            UNION ALL
            SELECT
                53010, 'USER', 1013, 'INTERVIEW',
                'INTERVIEW_RESCHEDULED', 'INTERVIEW_EVENT', 52010, 1,
                '面试已改期', '第四轮面试时间已更新，请查看详情。',
                'INTERVIEW_DETAIL', 51004, 0, 0, 0
            UNION ALL
            SELECT
                53011, 'USER', 1013, 'SYSTEM',
                'SYSTEM_ANNOUNCEMENT', 'SYSTEM_ANNOUNCEMENT', 54002, 1,
                '演示已发布公告', '用于验证 USER 定向持久收件事实。',
                'NONE', NULL, 0, 0, 0
            UNION ALL
            SELECT
                53012, 'ENTERPRISE', 2002, 'SYSTEM',
                'SYSTEM_ANNOUNCEMENT', 'SYSTEM_ANNOUNCEMENT', 54003, 1,
                '演示已撤回公告',
                '用于验证 ENTERPRISE 定向公告撤回。',
                'NONE', NULL, 0, 0, 1
        ) expected
          ON expected.id = actual.id
         AND expected.recipient_type = actual.recipient_type
         AND expected.recipient_id = actual.recipient_id
         AND expected.category = actual.category
         AND expected.type = actual.type
         AND expected.source_type = actual.source_type
         AND expected.source_id = actual.source_id
         AND expected.source_version = actual.source_version
         AND actual.dedupe_key = LOWER(SHA2(
             CONCAT(
                 expected.recipient_type, ':',
                 expected.recipient_id, ':',
                 expected.type, ':',
                 expected.source_type, ':',
                 expected.source_id, ':',
                 expected.source_version
             ),
             256
         ))
         AND expected.title = actual.title
         AND expected.content = actual.content
         AND expected.action_kind = actual.action_kind
         AND expected.action_resource_id <=> actual.action_resource_id
         AND expected.read_is_set = (actual.read_at IS NOT NULL)
         AND expected.archived_is_set = (actual.archived_at IS NOT NULL)
         AND expected.withdrawn_is_set = (actual.withdrawn_at IS NOT NULL)
    )
);

START TRANSACTION;
CALL verify_interview_notification_constraints();
ROLLBACK;

DROP PROCEDURE verify_interview_notification_constraints;
DROP PROCEDURE assert_interview_notification_equals;

SELECT 'INTERVIEW_NOTIFICATION_SCHEMA_VERIFICATION=PASS' AS result;
