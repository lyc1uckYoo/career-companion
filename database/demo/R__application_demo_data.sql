-- TASK-0023 local-only deterministic Application data.
-- Run after V001..V006 and all earlier demo scripts. Six fixture applicants
-- submit the existing visible Job 31003 to demonstrate every Application state.

SET @application_demo_now = CURRENT_TIMESTAMP(3);

INSERT INTO applicant_account
    (id, username, password_hash, password_algorithm, nickname, phone, email, status)
VALUES
    (1011, 'application-submitted',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', '投递演示-已提交', '13800000111',
     'application.submitted@example.test', 'ACTIVE'),
    (1012, 'application-screening',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', '投递演示-筛选中', '13800000112',
     'application.screening@example.test', 'ACTIVE'),
    (1013, 'application-interview',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', '投递演示-面试中', '13800000113',
     'application.interview@example.test', 'ACTIVE'),
    (1014, 'application-offer',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', '投递演示-已Offer', '13800000114',
     'application.offer@example.test', 'ACTIVE'),
    (1015, 'application-rejected',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', '投递演示-已拒绝', '13800000115',
     'application.rejected@example.test', 'ACTIVE'),
    (1016, 'application-withdrawn',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', '投递演示-已撤回', '13800000116',
     'application.withdrawn@example.test', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    password_hash = IF(
        id = VALUES(id) AND username = VALUES(username),
        password_hash,
        NULL
    );

INSERT INTO applicant_resume
    (id, applicant_id, title, description, status, is_default, template_code,
     name, phone, email, target_position, avatar_url, completeness, version)
VALUES
    (11011, 1011, '投递演示简历-已提交', 'Application六态演示数据',
     'ACTIVE', 0, 'BASIC_01', '投递演示-已提交', '13800000111',
     'application.submitted@example.test', 'Java 后端工程师', NULL, 80, 0),
    (11012, 1012, '投递演示简历-筛选中', 'Application六态演示数据',
     'ACTIVE', 0, 'BASIC_01', '投递演示-筛选中', '13800000112',
     'application.screening@example.test', 'Java 后端工程师', NULL, 80, 0),
    (11013, 1013, '投递演示简历-面试中', 'Application六态演示数据',
     'ACTIVE', 0, 'BASIC_01', '投递演示-面试中', '13800000113',
     'application.interview@example.test', 'Java 后端工程师', NULL, 80, 0),
    (11014, 1014, '投递演示简历-已Offer', 'Application六态演示数据',
     'ACTIVE', 0, 'BASIC_01', '投递演示-已Offer', '13800000114',
     'application.offer@example.test', 'Java 后端工程师', NULL, 80, 0),
    (11015, 1015, '投递演示简历-已拒绝', 'Application六态演示数据',
     'ACTIVE', 0, 'BASIC_01', '投递演示-已拒绝', '13800000115',
     'application.rejected@example.test', 'Java 后端工程师', NULL, 80, 0),
    (11016, 1016, '投递演示简历-已撤回', 'Application六态演示数据',
     'ACTIVE', 0, 'BASIC_01', '投递演示-已撤回', '13800000116',
     'application.withdrawn@example.test', 'Java 后端工程师', NULL, 80, 0)
ON DUPLICATE KEY UPDATE
    title = IF(applicant_id = VALUES(applicant_id), VALUES(title), NULL),
    description = VALUES(description),
    status = VALUES(status),
    is_default = VALUES(is_default),
    template_code = VALUES(template_code),
    name = VALUES(name),
    phone = VALUES(phone),
    email = VALUES(email),
    target_position = VALUES(target_position),
    completeness = VALUES(completeness),
    version = VALUES(version);

INSERT INTO job_application
    (id, applicant_id, company_id, job_id, source_resume_id,
     source_resume_version, job_content_version, job_title_snapshot,
     company_name_snapshot, status, version, idempotency_key,
     submission_request_hash, submitted_at, updated_at, terminal_at)
SELECT
    fixture.id,
    fixture.applicant_id,
    21002,
    31003,
    fixture.resume_id,
    0,
    0,
    'Java后端工程师',
    '远航智能科技',
    fixture.status,
    fixture.version,
    CONCAT('demo-application-', fixture.id),
    LOWER(SHA2(
        CONCAT(
            '{"jobId":31003,"resumeId":',
            fixture.resume_id,
            '}'
        ),
        256
    )),
    DATE_SUB(@application_demo_now, INTERVAL 2 DAY),
    DATE_ADD(
        DATE_SUB(@application_demo_now, INTERVAL 2 DAY),
        INTERVAL fixture.version HOUR
    ),
    IF(
        fixture.status IN ('REJECTED', 'WITHDRAWN'),
        DATE_ADD(
            DATE_SUB(@application_demo_now, INTERVAL 2 DAY),
            INTERVAL fixture.version HOUR
        ),
        NULL
    )
FROM (
    SELECT 41001 id, 1011 applicant_id, 11011 resume_id,
           'SUBMITTED' status, 0 version
    UNION ALL
    SELECT 41002, 1012, 11012, 'SCREENING', 1
    UNION ALL
    SELECT 41003, 1013, 11013, 'INTERVIEW', 2
    UNION ALL
    SELECT 41004, 1014, 11014, 'OFFER', 3
    UNION ALL
    SELECT 41005, 1015, 11015, 'REJECTED', 1
    UNION ALL
    SELECT 41006, 1016, 11016, 'WITHDRAWN', 1
) fixture
LEFT JOIN job_application existing ON existing.id = fixture.id
WHERE existing.id IS NULL;

INSERT INTO application_resume_snapshot
    (application_id, schema_version, resume_title, template_code,
     applicant_name, phone, email, target_position, avatar_url,
     completeness, snapshot_json, content_hash, created_at)
SELECT
    payload.application_id,
    1,
    payload.resume_title,
    'BASIC_01',
    payload.applicant_name,
    payload.phone,
    payload.email,
    'Java 后端工程师',
    NULL,
    80,
    payload.snapshot_json,
    LOWER(SHA2(CAST(payload.snapshot_json AS CHAR CHARACTER SET utf8mb4), 256)),
    DATE_SUB(@application_demo_now, INTERVAL 2 DAY)
FROM (
    SELECT
        application.id AS application_id,
        resume.title AS resume_title,
        resume.description AS resume_description,
        resume.name AS applicant_name,
        resume.phone,
        resume.email,
        JSON_OBJECT(
            'title', resume.title,
            'description', resume.description,
            'templateCode', resume.template_code,
            'name', resume.name,
            'phone', resume.phone,
            'email', resume.email,
            'targetPosition', resume.target_position,
            'avatarUrl', resume.avatar_url,
            'completeness', resume.completeness,
            'education', JSON_ARRAY(),
            'experiences', JSON_ARRAY(),
            'skills', JSON_ARRAY()
        ) AS snapshot_json
    FROM job_application application
    INNER JOIN applicant_resume resume
        ON resume.id = application.source_resume_id
    WHERE application.id BETWEEN 41001 AND 41006
) payload
LEFT JOIN application_resume_snapshot existing
    ON existing.application_id = payload.application_id
WHERE existing.application_id IS NULL;

INSERT INTO application_event_record
    (id, application_id, action, before_status, after_status,
     before_version, after_version, principal_type, principal_id,
     reason, occurred_at, trace_id)
SELECT
    fixture.id,
    fixture.application_id,
    fixture.action,
    fixture.before_status,
    fixture.after_status,
    fixture.before_version,
    fixture.after_version,
    fixture.principal_type,
    fixture.principal_id,
    fixture.reason,
    DATE_ADD(
        DATE_SUB(@application_demo_now, INTERVAL 2 DAY),
        INTERVAL fixture.after_version HOUR
    ),
    fixture.trace_id
FROM (
    SELECT 42001 id, 41001 application_id, 'SUBMIT' action,
           NULL before_status, 'SUBMITTED' after_status,
           NULL before_version, 0 after_version, 'USER' principal_type,
           1011 principal_id, NULL reason, 'demo-app-41001-submit' trace_id
    UNION ALL
    SELECT 42002, 41002, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1012, NULL, 'demo-app-41002-submit'
    UNION ALL
    SELECT 42003, 41002, 'START_SCREENING', 'SUBMITTED', 'SCREENING', 0, 1,
           'ENTERPRISE', 2002, NULL, 'demo-app-41002-screen'
    UNION ALL
    SELECT 42004, 41003, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1013, NULL, 'demo-app-41003-submit'
    UNION ALL
    SELECT 42005, 41003, 'START_SCREENING', 'SUBMITTED', 'SCREENING', 0, 1,
           'ENTERPRISE', 2002, NULL, 'demo-app-41003-screen'
    UNION ALL
    SELECT 42006, 41003, 'ENTER_INTERVIEW', 'SCREENING', 'INTERVIEW', 1, 2,
           'ENTERPRISE', 2002, NULL, 'demo-app-41003-interview'
    UNION ALL
    SELECT 42007, 41004, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1014, NULL, 'demo-app-41004-submit'
    UNION ALL
    SELECT 42008, 41004, 'START_SCREENING', 'SUBMITTED', 'SCREENING', 0, 1,
           'ENTERPRISE', 2002, NULL, 'demo-app-41004-screen'
    UNION ALL
    SELECT 42009, 41004, 'ENTER_INTERVIEW', 'SCREENING', 'INTERVIEW', 1, 2,
           'ENTERPRISE', 2002, NULL, 'demo-app-41004-interview'
    UNION ALL
    SELECT 42010, 41004, 'MAKE_OFFER', 'INTERVIEW', 'OFFER', 2, 3,
           'ENTERPRISE', 2002, NULL, 'demo-app-41004-offer'
    UNION ALL
    SELECT 42011, 41005, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1015, NULL, 'demo-app-41005-submit'
    UNION ALL
    SELECT 42012, 41005, 'REJECT', 'SUBMITTED', 'REJECTED', 0, 1,
           'ENTERPRISE', 2002, '岗位要求不匹配', 'demo-app-41005-reject'
    UNION ALL
    SELECT 42013, 41006, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1016, NULL, 'demo-app-41006-submit'
    UNION ALL
    SELECT 42014, 41006, 'WITHDRAW', 'SUBMITTED', 'WITHDRAWN', 0, 1,
           'USER', 1016, '个人计划调整', 'demo-app-41006-withdraw'
) fixture
LEFT JOIN application_event_record existing ON existing.id = fixture.id
WHERE existing.id IS NULL;
