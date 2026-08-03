-- TASK-0028 deterministic local demo data.
-- Prerequisite order: V001..V007, identity/company/job/application demo data.
-- Re-running only inserts missing immutable facts and never updates history.

SET @task0028_now = UTC_TIMESTAMP(3);

INSERT INTO interview_schedule
    (id, application_id, applicant_id, company_id, job_id, round_no,
     method, scheduled_start_at, duration_minutes, location_details,
     enterprise_note, status, applicant_response, version, terminal_at,
     created_at, updated_at)
SELECT
    fixture.id,
    application.id,
    application.applicant_id,
    application.company_id,
    application.job_id,
    fixture.round_no,
    fixture.method,
    fixture.scheduled_start_at,
    fixture.duration_minutes,
    fixture.location_details,
    fixture.enterprise_note,
    fixture.status,
    fixture.applicant_response,
    fixture.version,
    fixture.terminal_at,
    fixture.created_at,
    fixture.updated_at
FROM (
    SELECT
        51001 id,
        1 round_no,
        'ONLINE' method,
        TIMESTAMPADD(DAY, -7, @task0028_now) scheduled_start_at,
        60 duration_minutes,
        'https://meet.example.test/demo-round-1' location_details,
        '第一轮技术面试' enterprise_note,
        'COMPLETED' status,
        'CONFIRMED' applicant_response,
        2 version,
        TIMESTAMPADD(DAY, -6, @task0028_now) terminal_at,
        TIMESTAMPADD(DAY, -8, @task0028_now) created_at,
        TIMESTAMPADD(DAY, -6, @task0028_now) updated_at
    UNION ALL
    SELECT
        51002,
        2,
        'OFFLINE',
        TIMESTAMPADD(DAY, -3, @task0028_now),
        90,
        '杭州市西湖区示例路 28 号',
        '第二轮业务面试',
        'CANCELLED',
        'DECLINED',
        2,
        TIMESTAMPADD(DAY, -4, @task0028_now),
        TIMESTAMPADD(DAY, -5, @task0028_now),
        TIMESTAMPADD(DAY, -4, @task0028_now)
    UNION ALL
    SELECT
        51003,
        3,
        'ONLINE',
        TIMESTAMPADD(DAY, -2, @task0028_now),
        60,
        '会议号 DEMO-NO-SHOW',
        NULL,
        'NO_SHOW',
        'PENDING',
        1,
        TIMESTAMPADD(HOUR, 2, TIMESTAMPADD(DAY, -2, @task0028_now)),
        TIMESTAMPADD(DAY, -3, @task0028_now),
        TIMESTAMPADD(HOUR, 2, TIMESTAMPADD(DAY, -2, @task0028_now))
    UNION ALL
    SELECT
        51004,
        4,
        'ONLINE',
        TIMESTAMPADD(DAY, 2, @task0028_now),
        60,
        'https://meet.example.test/demo-round-4-rescheduled',
        '第四轮终面',
        'SCHEDULED',
        'PENDING',
        1,
        NULL,
        TIMESTAMPADD(HOUR, -1, @task0028_now),
        TIMESTAMPADD(MICROSECOND, 0, @task0028_now)
) fixture
JOIN job_application application
  ON application.id = 41003
 AND application.status = 'INTERVIEW'
LEFT JOIN interview_schedule existing
  ON existing.id = fixture.id
WHERE existing.id IS NULL;

INSERT INTO interview_event_record
    (id, interview_id, action, before_status, after_status,
     before_response, after_response, before_version, after_version,
     scheduled_start_at, duration_minutes, method, location_details,
     enterprise_note, actor_type, actor_id, reason, occurred_at, trace_id)
SELECT
    fixture.id,
    fixture.interview_id,
    fixture.action,
    fixture.before_status,
    fixture.after_status,
    fixture.before_response,
    fixture.after_response,
    fixture.before_version,
    fixture.after_version,
    fixture.scheduled_start_at,
    fixture.duration_minutes,
    fixture.method,
    fixture.location_details,
    fixture.enterprise_note,
    fixture.actor_type,
    fixture.actor_id,
    fixture.reason,
    fixture.occurred_at,
    fixture.trace_id
FROM (
    SELECT
        52001 id, 51001 interview_id, 'SCHEDULE' action,
        NULL before_status, 'SCHEDULED' after_status,
        NULL before_response, 'PENDING' after_response,
        NULL before_version, 0 after_version,
        TIMESTAMPADD(DAY, -7, @task0028_now) scheduled_start_at,
        60 duration_minutes, 'ONLINE' method,
        'https://meet.example.test/demo-round-1' location_details,
        '第一轮技术面试' enterprise_note,
        'ENTERPRISE' actor_type, 2002 actor_id, NULL reason,
        TIMESTAMPADD(DAY, -8, @task0028_now) occurred_at,
        'demo-interview-51001-schedule' trace_id
    UNION ALL
    SELECT
        52002, 51001, 'CONFIRM',
        'SCHEDULED', 'SCHEDULED', 'PENDING', 'CONFIRMED', 0, 1,
        TIMESTAMPADD(DAY, -7, @task0028_now),
        60, 'ONLINE', 'https://meet.example.test/demo-round-1',
        '第一轮技术面试', 'USER', 1013, NULL,
        TIMESTAMPADD(HOUR, 1, TIMESTAMPADD(DAY, -8, @task0028_now)),
        'demo-interview-51001-confirm'
    UNION ALL
    SELECT
        52003, 51001, 'COMPLETE',
        'SCHEDULED', 'COMPLETED', 'CONFIRMED', 'CONFIRMED', 1, 2,
        TIMESTAMPADD(DAY, -7, @task0028_now),
        60, 'ONLINE', 'https://meet.example.test/demo-round-1',
        '第一轮技术面试', 'ENTERPRISE', 2002, NULL,
        TIMESTAMPADD(DAY, -6, @task0028_now),
        'demo-interview-51001-complete'
    UNION ALL
    SELECT
        52004, 51002, 'SCHEDULE',
        NULL, 'SCHEDULED', NULL, 'PENDING', NULL, 0,
        TIMESTAMPADD(DAY, -3, @task0028_now),
        90, 'OFFLINE', '杭州市西湖区示例路 28 号',
        '第二轮业务面试', 'ENTERPRISE', 2002, NULL,
        TIMESTAMPADD(DAY, -5, @task0028_now),
        'demo-interview-51002-schedule'
    UNION ALL
    SELECT
        52005, 51002, 'CONFIRM',
        'SCHEDULED', 'SCHEDULED', 'PENDING', 'CONFIRMED', 0, 1,
        TIMESTAMPADD(DAY, -3, @task0028_now),
        90, 'OFFLINE', '杭州市西湖区示例路 28 号',
        '第二轮业务面试', 'USER', 1013, NULL,
        TIMESTAMPADD(HOUR, 1, TIMESTAMPADD(DAY, -5, @task0028_now)),
        'demo-interview-51002-confirm'
    UNION ALL
    SELECT
        52006, 51002, 'DECLINE',
        'SCHEDULED', 'CANCELLED', 'CONFIRMED', 'DECLINED', 1, 2,
        TIMESTAMPADD(DAY, -3, @task0028_now),
        90, 'OFFLINE', '杭州市西湖区示例路 28 号',
        '第二轮业务面试', 'USER', 1013, '时间冲突',
        TIMESTAMPADD(DAY, -4, @task0028_now),
        'demo-interview-51002-decline'
    UNION ALL
    SELECT
        52007, 51003, 'SCHEDULE',
        NULL, 'SCHEDULED', NULL, 'PENDING', NULL, 0,
        TIMESTAMPADD(DAY, -2, @task0028_now),
        60, 'ONLINE', '会议号 DEMO-NO-SHOW',
        NULL, 'ENTERPRISE', 2002, NULL,
        TIMESTAMPADD(DAY, -3, @task0028_now),
        'demo-interview-51003-schedule'
    UNION ALL
    SELECT
        52008, 51003, 'MARK_NO_SHOW',
        'SCHEDULED', 'NO_SHOW', 'PENDING', 'PENDING', 0, 1,
        TIMESTAMPADD(DAY, -2, @task0028_now),
        60, 'ONLINE', '会议号 DEMO-NO-SHOW',
        NULL, 'ENTERPRISE', 2002, NULL,
        TIMESTAMPADD(HOUR, 2, TIMESTAMPADD(DAY, -2, @task0028_now)),
        'demo-interview-51003-no-show'
    UNION ALL
    SELECT
        52009, 51004, 'SCHEDULE',
        NULL, 'SCHEDULED', NULL, 'PENDING', NULL, 0,
        TIMESTAMPADD(DAY, 1, @task0028_now),
        60, 'ONLINE', 'https://meet.example.test/demo-round-4',
        '第四轮终面', 'ENTERPRISE', 2002, NULL,
        TIMESTAMPADD(HOUR, -1, @task0028_now),
        'demo-interview-51004-schedule'
    UNION ALL
    SELECT
        52010, 51004, 'RESCHEDULE',
        'SCHEDULED', 'SCHEDULED', 'PENDING', 'PENDING', 0, 1,
        TIMESTAMPADD(DAY, 2, @task0028_now),
        60, 'ONLINE',
        'https://meet.example.test/demo-round-4-rescheduled',
        '第四轮终面', 'ENTERPRISE', 2002, NULL,
        TIMESTAMPADD(MICROSECOND, 0, @task0028_now),
        'demo-interview-51004-reschedule'
) fixture
JOIN interview_schedule interview
  ON interview.id = fixture.interview_id
LEFT JOIN interview_event_record existing
  ON existing.id = fixture.id
WHERE existing.id IS NULL;

INSERT INTO system_announcement
    (id, title, content, audience_type, target_principal_id, status,
     version, created_by, created_at, updated_at, published_at, withdrawn_at)
SELECT
    fixture.id,
    fixture.title,
    fixture.content,
    fixture.audience_type,
    fixture.target_principal_id,
    fixture.status,
    fixture.version,
    fixture.created_by,
    fixture.created_at,
    fixture.updated_at,
    fixture.published_at,
    fixture.withdrawn_at
FROM (
    SELECT
        54001 id,
        '演示草稿公告' title,
        '仅用于验证草稿状态和 CREATE 审计事件。' content,
        'ALL' audience_type,
        NULL target_principal_id,
        'DRAFT' status,
        0 version,
        3001 created_by,
        TIMESTAMPADD(DAY, -3, @task0028_now) created_at,
        TIMESTAMPADD(DAY, -3, @task0028_now) updated_at,
        NULL published_at,
        NULL withdrawn_at
    UNION ALL
    SELECT
        54002,
        '演示已发布公告',
        '用于验证 USER 定向持久收件事实。',
        'USER_ONE',
        1013,
        'PUBLISHED',
        1,
        3001,
        TIMESTAMPADD(DAY, -2, @task0028_now),
        TIMESTAMPADD(DAY, -2, @task0028_now),
        TIMESTAMPADD(DAY, -2, @task0028_now),
        NULL
    UNION ALL
    SELECT
        54003,
        '演示已撤回公告',
        '用于验证 ENTERPRISE 定向公告撤回。',
        'ENTERPRISE_ONE',
        2002,
        'WITHDRAWN',
        2,
        3001,
        TIMESTAMPADD(DAY, -1, @task0028_now),
        TIMESTAMPADD(MICROSECOND, 0, @task0028_now),
        TIMESTAMPADD(HOUR, 1, TIMESTAMPADD(DAY, -1, @task0028_now)),
        TIMESTAMPADD(MICROSECOND, 0, @task0028_now)
) fixture
JOIN admin_account admin
  ON admin.id = fixture.created_by
LEFT JOIN system_announcement existing
  ON existing.id = fixture.id
WHERE existing.id IS NULL;

INSERT INTO system_announcement_event
    (id, announcement_id, action, before_status, after_status,
     before_version, after_version, content_hash, audience_type,
     target_principal_id, actor_type, actor_id, reason, occurred_at, trace_id)
SELECT
    fixture.id,
    fixture.announcement_id,
    fixture.action,
    fixture.before_status,
    fixture.after_status,
    fixture.before_version,
    fixture.after_version,
    LOWER(SHA2(fixture.canonical_snapshot, 256)),
    fixture.audience_type,
    fixture.target_principal_id,
    'ADMIN',
    3001,
    fixture.reason,
    fixture.occurred_at,
    fixture.trace_id
FROM (
    SELECT
        55001 id,
        54001 announcement_id,
        'CREATE' action,
        NULL before_status,
        'DRAFT' after_status,
        NULL before_version,
        0 after_version,
        '{"title":"演示草稿公告","content":"仅用于验证草稿状态和 CREATE 审计事件。","audienceType":"ALL","targetPrincipalId":null}'
            canonical_snapshot,
        'ALL' audience_type,
        NULL target_principal_id,
        NULL reason,
        TIMESTAMPADD(DAY, -3, @task0028_now) occurred_at,
        'demo-announcement-54001-create' trace_id
    UNION ALL
    SELECT
        55002, 54002, 'CREATE', NULL, 'DRAFT', NULL, 0,
        '{"title":"演示已发布公告","content":"用于验证 USER 定向持久收件事实。","audienceType":"USER_ONE","targetPrincipalId":1013}',
        'USER_ONE', 1013, NULL,
        TIMESTAMPADD(DAY, -2, @task0028_now),
        'demo-announcement-54002-create'
    UNION ALL
    SELECT
        55003, 54002, 'PUBLISH', 'DRAFT', 'PUBLISHED', 0, 1,
        '{"title":"演示已发布公告","content":"用于验证 USER 定向持久收件事实。","audienceType":"USER_ONE","targetPrincipalId":1013}',
        'USER_ONE', 1013, NULL,
        TIMESTAMPADD(DAY, -2, @task0028_now),
        'demo-announcement-54002-publish'
    UNION ALL
    SELECT
        55004, 54003, 'CREATE', NULL, 'DRAFT', NULL, 0,
        '{"title":"演示已撤回公告","content":"用于验证 ENTERPRISE 定向公告撤回。","audienceType":"ENTERPRISE_ONE","targetPrincipalId":2002}',
        'ENTERPRISE_ONE', 2002, NULL,
        TIMESTAMPADD(DAY, -1, @task0028_now),
        'demo-announcement-54003-create'
    UNION ALL
    SELECT
        55005, 54003, 'PUBLISH', 'DRAFT', 'PUBLISHED', 0, 1,
        '{"title":"演示已撤回公告","content":"用于验证 ENTERPRISE 定向公告撤回。","audienceType":"ENTERPRISE_ONE","targetPrincipalId":2002}',
        'ENTERPRISE_ONE', 2002, NULL,
        TIMESTAMPADD(HOUR, 1, TIMESTAMPADD(DAY, -1, @task0028_now)),
        'demo-announcement-54003-publish'
    UNION ALL
    SELECT
        55006, 54003, 'WITHDRAW', 'PUBLISHED', 'WITHDRAWN', 1, 2,
        '{"title":"演示已撤回公告","content":"用于验证 ENTERPRISE 定向公告撤回。","audienceType":"ENTERPRISE_ONE","targetPrincipalId":2002}',
        'ENTERPRISE_ONE', 2002, '演示撤回',
        TIMESTAMPADD(MICROSECOND, 0, @task0028_now),
        'demo-announcement-54003-withdraw'
) fixture
JOIN system_announcement announcement
  ON announcement.id = fixture.announcement_id
LEFT JOIN system_announcement_event existing
  ON existing.id = fixture.id
WHERE existing.id IS NULL;

INSERT INTO notification
    (id, recipient_type, recipient_id, category, type, source_type,
     source_id, source_version, dedupe_key, title, content, action_kind,
     action_resource_id, read_at, archived_at, withdrawn_at, created_at)
SELECT
    fixture.id,
    fixture.recipient_type,
    fixture.recipient_id,
    fixture.category,
    fixture.type,
    fixture.source_type,
    fixture.source_id,
    fixture.source_version,
    LOWER(SHA2(
        CONCAT(
            fixture.recipient_type, ':',
            fixture.recipient_id, ':',
            fixture.type, ':',
            fixture.source_type, ':',
            fixture.source_id, ':',
            fixture.source_version
        ),
        256
    )),
    fixture.title,
    fixture.content,
    fixture.action_kind,
    fixture.action_resource_id,
    fixture.read_at,
    fixture.archived_at,
    fixture.withdrawn_at,
    fixture.created_at
FROM (
    SELECT
        53001 id, 'USER' recipient_type, 1013 recipient_id,
        'INTERVIEW' category, 'INTERVIEW_SCHEDULED' type,
        'INTERVIEW_EVENT' source_type, 52001 source_id, 0 source_version,
        '面试已安排' title, '第一轮面试安排已创建，请查看详情。' content,
        'INTERVIEW_DETAIL' action_kind, 51001 action_resource_id,
        TIMESTAMPADD(HOUR, 1, TIMESTAMPADD(DAY, -8, @task0028_now)) read_at,
        NULL archived_at, NULL withdrawn_at,
        TIMESTAMPADD(DAY, -8, @task0028_now) created_at
    UNION ALL
    SELECT
        53002, 'ENTERPRISE', 2002, 'INTERVIEW', 'INTERVIEW_CONFIRMED',
        'INTERVIEW_EVENT', 52002, 1,
        '求职者已确认面试', '求职者已确认第一轮面试。',
        'INTERVIEW_DETAIL', 51001, NULL, NULL, NULL,
        TIMESTAMPADD(HOUR, 1, TIMESTAMPADD(DAY, -8, @task0028_now))
    UNION ALL
    SELECT
        53003, 'USER', 1013, 'INTERVIEW', 'INTERVIEW_COMPLETED',
        'INTERVIEW_EVENT', 52003, 2,
        '面试已完成', '第一轮面试已标记完成。',
        'INTERVIEW_DETAIL', 51001, NULL, NULL, NULL,
        TIMESTAMPADD(DAY, -6, @task0028_now)
    UNION ALL
    SELECT
        53004, 'USER', 1013, 'INTERVIEW', 'INTERVIEW_SCHEDULED',
        'INTERVIEW_EVENT', 52004, 0,
        '面试已安排', '第二轮面试安排已创建，请查看详情。',
        'INTERVIEW_DETAIL', 51002, NULL, NULL, NULL,
        TIMESTAMPADD(DAY, -5, @task0028_now)
    UNION ALL
    SELECT
        53005, 'ENTERPRISE', 2002, 'INTERVIEW', 'INTERVIEW_CONFIRMED',
        'INTERVIEW_EVENT', 52005, 1,
        '求职者已确认面试', '求职者已确认第二轮面试。',
        'INTERVIEW_DETAIL', 51002, NULL, NULL, NULL,
        TIMESTAMPADD(HOUR, 1, TIMESTAMPADD(DAY, -5, @task0028_now))
    UNION ALL
    SELECT
        53006, 'ENTERPRISE', 2002, 'INTERVIEW', 'INTERVIEW_DECLINED',
        'INTERVIEW_EVENT', 52006, 2,
        '求职者已拒绝面试', '求职者已拒绝第二轮面试，请查看详情。',
        'INTERVIEW_DETAIL', 51002, NULL, NULL, NULL,
        TIMESTAMPADD(DAY, -4, @task0028_now)
    UNION ALL
    SELECT
        53007, 'USER', 1013, 'INTERVIEW', 'INTERVIEW_SCHEDULED',
        'INTERVIEW_EVENT', 52007, 0,
        '面试已安排', '第三轮面试安排已创建，请查看详情。',
        'INTERVIEW_DETAIL', 51003, NULL, NULL, NULL,
        TIMESTAMPADD(DAY, -3, @task0028_now)
    UNION ALL
    SELECT
        53008, 'USER', 1013, 'INTERVIEW', 'INTERVIEW_NO_SHOW',
        'INTERVIEW_EVENT', 52008, 1,
        '面试已标记缺席', '第三轮面试已标记缺席。',
        'INTERVIEW_DETAIL', 51003, NULL, NULL, NULL,
        TIMESTAMPADD(HOUR, 2, TIMESTAMPADD(DAY, -2, @task0028_now))
    UNION ALL
    SELECT
        53009, 'USER', 1013, 'INTERVIEW', 'INTERVIEW_SCHEDULED',
        'INTERVIEW_EVENT', 52009, 0,
        '面试已安排', '第四轮面试安排已创建，请查看详情。',
        'INTERVIEW_DETAIL', 51004, NULL, NULL, NULL,
        TIMESTAMPADD(HOUR, -1, @task0028_now)
    UNION ALL
    SELECT
        53010, 'USER', 1013, 'INTERVIEW', 'INTERVIEW_RESCHEDULED',
        'INTERVIEW_EVENT', 52010, 1,
        '面试已改期', '第四轮面试时间已更新，请查看详情。',
        'INTERVIEW_DETAIL', 51004, NULL, NULL, NULL,
        TIMESTAMPADD(MICROSECOND, 0, @task0028_now)
    UNION ALL
    SELECT
        53011, 'USER', 1013, 'SYSTEM', 'SYSTEM_ANNOUNCEMENT',
        'SYSTEM_ANNOUNCEMENT', 54002, 1,
        '演示已发布公告', '用于验证 USER 定向持久收件事实。',
        'NONE', NULL, NULL, NULL, NULL,
        TIMESTAMPADD(DAY, -2, @task0028_now)
    UNION ALL
    SELECT
        53012, 'ENTERPRISE', 2002, 'SYSTEM', 'SYSTEM_ANNOUNCEMENT',
        'SYSTEM_ANNOUNCEMENT', 54003, 1,
        '演示已撤回公告', '用于验证 ENTERPRISE 定向公告撤回。',
        'NONE', NULL, NULL, NULL,
        TIMESTAMPADD(MICROSECOND, 0, @task0028_now),
        TIMESTAMPADD(HOUR, 1, TIMESTAMPADD(DAY, -1, @task0028_now))
) fixture
LEFT JOIN notification existing
  ON existing.id = fixture.id
WHERE existing.id IS NULL;
