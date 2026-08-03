-- TASK-0018 local-only deterministic JobPosition data.
-- Run after V001..V005 and the identity/enterprise review demo scripts.
-- Dates are rebuilt relative to the current execution time so the public,
-- expired and renewal scenarios do not depend on a permanently future year.

SET @job_demo_now = CURRENT_TIMESTAMP(3);

INSERT INTO job_position
    (id, company_id, title, employment_type, city, address,
     salary_min, salary_max, salary_description, experience_level,
     education_level, major_requirement, description, requirements,
     responsibilities, urgent, lifecycle_status, version, content_version,
     submitted_content_version, approved_content_version, submitted_at,
     published_at, offline_at, expires_at, created_at, updated_at)
VALUES
    (31001, 21002, 'Java后端工程师（草稿）', 'FULL_TIME', '深圳',
     '深圳市南山区演示路2号', 15000, 25000, NULL,
     'ONE_TO_THREE_YEARS', 'BACHELOR', '计算机相关专业',
     '负责招聘平台后端服务与领域能力建设。',
     '熟悉Java、Spring Boot和关系型数据库开发。',
     '参与需求分析、接口设计、测试与本地交付。', FALSE,
     'DRAFT', 0, 0, NULL, NULL, NULL, NULL, NULL,
     DATE_ADD(@job_demo_now, INTERVAL 30 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 4 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 4 DAY)),
    (31002, 21002, 'AI应用工程师（待审核）', 'FULL_TIME', '深圳',
     '深圳市南山区演示路2号', 18000, 30000, NULL,
     'ONE_TO_THREE_YEARS', 'BACHELOR', '人工智能或计算机相关专业',
     '负责Agent业务编排、工具调用和评估体系建设。',
     '熟悉大模型应用、Java服务和结构化工具调用。',
     '建设可测试、可观测且具备权限边界的Agent链路。', TRUE,
     'PENDING_REVIEW', 1, 0, 0, NULL,
     DATE_SUB(@job_demo_now, INTERVAL 3 DAY), NULL, NULL,
     DATE_ADD(@job_demo_now, INTERVAL 30 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 4 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 3 DAY)),
    (31003, 21002, 'Java后端工程师', 'FULL_TIME', '杭州',
     '杭州市余杭区未来科技城演示园区', 16000, 28000, NULL,
     'FRESH_GRADUATE', 'BACHELOR', '计算机相关专业',
     '参与招聘平台核心后端、数据与智能化能力建设。',
     '接受应届生，掌握Java基础并理解Spring Boot。',
     '负责接口开发、自动化测试和线上问题复盘。', TRUE,
     'PUBLISHED', 2, 0, 0, 0,
     DATE_SUB(@job_demo_now, INTERVAL 3 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 2 DAY), NULL,
     DATE_ADD(@job_demo_now, INTERVAL 30 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 4 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 2 DAY)),
    (31004, 21002, '数据平台工程师（已拒绝）', 'FULL_TIME', '深圳',
     '深圳市南山区演示路2号', 17000, 29000, NULL,
     'ONE_TO_THREE_YEARS', 'BACHELOR', '计算机或数据相关专业',
     '负责招聘数据平台的采集、治理和查询服务建设。',
     '熟悉SQL、数据建模并具备后端服务开发能力。',
     '维护数据质量规则和面向业务的稳定查询接口。', FALSE,
     'REJECTED', 2, 0, 0, NULL,
     DATE_SUB(@job_demo_now, INTERVAL 3 DAY), NULL, NULL,
     DATE_ADD(@job_demo_now, INTERVAL 20 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 4 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 2 DAY)),
    (31005, 21002, '前端工程师（已下线）', 'FULL_TIME', '深圳',
     '深圳市南山区演示路2号', 14000, 24000, NULL,
     'ONE_TO_THREE_YEARS', 'BACHELOR', '计算机相关专业',
     '负责统一招聘前端和智能助手交互体验建设。',
     '熟悉Vue 3、TypeScript和前端工程化实践。',
     '负责页面状态、权限路由和自动化测试。', FALSE,
     'OFFLINE', 3, 0, 0, 0,
     DATE_SUB(@job_demo_now, INTERVAL 12 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 10 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 1 DAY),
     DATE_ADD(@job_demo_now, INTERVAL 20 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 14 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 1 DAY)),
    (31006, 21002, '测试开发工程师（已过期）', 'FULL_TIME', '杭州',
     '杭州市余杭区演示园区', 13000, 22000, NULL,
     'FRESH_GRADUATE', 'BACHELOR', '计算机相关专业',
     '负责招聘业务自动化测试和质量门禁体系建设。',
     '掌握Java测试框架、接口测试和数据库验证。',
     '建设稳定测试数据、回归脚本和验收证据。', FALSE,
     'PUBLISHED', 2, 0, 0, 0,
     DATE_SUB(@job_demo_now, INTERVAL 42 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 40 DAY), NULL,
     DATE_SUB(@job_demo_now, INTERVAL 1 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 45 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 1 DAY)),
    (31007, 21003, '平台工程师（企业资格隐藏）', 'FULL_TIME', '杭州',
     '杭州市余杭区演示路3号', 15000, 26000, NULL,
     'THREE_TO_FIVE_YEARS', 'BACHELOR', '计算机相关专业',
     '负责本地平台基础能力、可观测性与稳定性建设。',
     '熟悉服务治理、数据库和自动化交付流程。',
     '维护本地运行、故障诊断和工程质量基础。', FALSE,
     'PUBLISHED', 2, 0, 0, 0,
     DATE_SUB(@job_demo_now, INTERVAL 7 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 5 DAY), NULL,
     DATE_ADD(@job_demo_now, INTERVAL 45 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 8 DAY),
     DATE_SUB(@job_demo_now, INTERVAL 5 DAY))
ON DUPLICATE KEY UPDATE
    company_id = IF(
        (
            VALUES(company_id) = 21002
            AND EXISTS (
                SELECT 1
                FROM enterprise_account
                WHERE id = 2002
                  AND username = 'enterprise-active'
                  AND company_id = 21002
            )
        )
        OR (
            VALUES(company_id) = 21003
            AND EXISTS (
                SELECT 1
                FROM enterprise_account
                WHERE id = 2003
                  AND username = 'enterprise-rejected'
                  AND company_id = 21003
            )
        ),
        VALUES(company_id),
        NULL
    ),
    title = VALUES(title),
    employment_type = VALUES(employment_type),
    city = VALUES(city),
    address = VALUES(address),
    salary_min = VALUES(salary_min),
    salary_max = VALUES(salary_max),
    salary_description = VALUES(salary_description),
    experience_level = VALUES(experience_level),
    education_level = VALUES(education_level),
    major_requirement = VALUES(major_requirement),
    description = VALUES(description),
    requirements = VALUES(requirements),
    responsibilities = VALUES(responsibilities),
    urgent = VALUES(urgent),
    lifecycle_status = VALUES(lifecycle_status),
    version = VALUES(version),
    content_version = VALUES(content_version),
    submitted_content_version = VALUES(submitted_content_version),
    approved_content_version = VALUES(approved_content_version),
    submitted_at = VALUES(submitted_at),
    published_at = VALUES(published_at),
    offline_at = VALUES(offline_at),
    expires_at = VALUES(expires_at),
    created_at = VALUES(created_at),
    updated_at = VALUES(updated_at);

DELETE FROM job_position_tag
WHERE job_id BETWEEN 31001 AND 31007;

INSERT INTO job_position_tag
    (job_id, normalized_value, display_value, sort_order)
VALUES
    (31001, 'java', 'Java', 0),
    (31001, 'spring boot', 'Spring Boot', 1),
    (31002, 'agent', 'Agent', 0),
    (31002, 'llm', 'LLM', 1),
    (31003, 'java', 'Java', 0),
    (31003, 'spring boot', 'Spring Boot', 1),
    (31003, 'mysql', 'MySQL', 2),
    (31004, 'sql', 'SQL', 0),
    (31004, 'data modeling', 'Data Modeling', 1),
    (31005, 'vue 3', 'Vue 3', 0),
    (31005, 'typescript', 'TypeScript', 1),
    (31006, 'junit', 'JUnit', 0),
    (31006, 'mysql', 'MySQL', 1),
    (31007, 'observability', 'Observability', 0),
    (31007, 'mysql', 'MySQL', 1);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32001, 31001, 'CREATE', NULL, 'DRAFT', NULL, 0, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31001-create',
    DATE_SUB(@job_demo_now, INTERVAL 4 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32001);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32002, 31002, 'CREATE', NULL, 'DRAFT', NULL, 0, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31002-create',
    DATE_SUB(@job_demo_now, INTERVAL 4 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32002);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32003, 31002, 'SUBMIT_REVIEW', 'DRAFT', 'PENDING_REVIEW', 0, 1, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31002-submit',
    DATE_SUB(@job_demo_now, INTERVAL 3 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32003);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32004, 31003, 'CREATE', NULL, 'DRAFT', NULL, 0, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31003-create',
    DATE_SUB(@job_demo_now, INTERVAL 4 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32004);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32005, 31003, 'SUBMIT_REVIEW', 'DRAFT', 'PENDING_REVIEW', 0, 1, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31003-submit',
    DATE_SUB(@job_demo_now, INTERVAL 3 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32005);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32006, 31003, 'APPROVE', 'PENDING_REVIEW', 'PUBLISHED', 1, 2, 0, NULL,
    'ADMIN', 3001, 'demo-job-31003-approve',
    DATE_SUB(@job_demo_now, INTERVAL 2 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32006);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32007, 31004, 'CREATE', NULL, 'DRAFT', NULL, 0, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31004-create',
    DATE_SUB(@job_demo_now, INTERVAL 4 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32007);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32008, 31004, 'SUBMIT_REVIEW', 'DRAFT', 'PENDING_REVIEW', 0, 1, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31004-submit',
    DATE_SUB(@job_demo_now, INTERVAL 3 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32008);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32009, 31004, 'REJECT', 'PENDING_REVIEW', 'REJECTED', 1, 2, 0,
    '职位职责和技能要求需要进一步明确。',
    'ADMIN', 3001, 'demo-job-31004-reject',
    DATE_SUB(@job_demo_now, INTERVAL 2 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32009);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32010, 31005, 'CREATE', NULL, 'DRAFT', NULL, 0, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31005-create',
    DATE_SUB(@job_demo_now, INTERVAL 14 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32010);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32011, 31005, 'SUBMIT_REVIEW', 'DRAFT', 'PENDING_REVIEW', 0, 1, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31005-submit',
    DATE_SUB(@job_demo_now, INTERVAL 12 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32011);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32012, 31005, 'APPROVE', 'PENDING_REVIEW', 'PUBLISHED', 1, 2, 0, NULL,
    'ADMIN', 3001, 'demo-job-31005-approve',
    DATE_SUB(@job_demo_now, INTERVAL 10 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32012);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32013, 31005, 'OFFLINE', 'PUBLISHED', 'OFFLINE', 2, 3, 0,
    '招聘名额已满',
    'ENTERPRISE', 2002, 'demo-job-31005-offline',
    DATE_SUB(@job_demo_now, INTERVAL 1 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32013);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32014, 31006, 'CREATE', NULL, 'DRAFT', NULL, 0, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31006-create',
    DATE_SUB(@job_demo_now, INTERVAL 45 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32014);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32015, 31006, 'SUBMIT_REVIEW', 'DRAFT', 'PENDING_REVIEW', 0, 1, 0, NULL,
    'ENTERPRISE', 2002, 'demo-job-31006-submit',
    DATE_SUB(@job_demo_now, INTERVAL 42 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32015);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32016, 31006, 'APPROVE', 'PENDING_REVIEW', 'PUBLISHED', 1, 2, 0, NULL,
    'ADMIN', 3001, 'demo-job-31006-approve',
    DATE_SUB(@job_demo_now, INTERVAL 40 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32016);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32017, 31007, 'CREATE', NULL, 'DRAFT', NULL, 0, 0, NULL,
    'ENTERPRISE', 2003, 'demo-job-31007-create',
    DATE_SUB(@job_demo_now, INTERVAL 8 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32017);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32018, 31007, 'SUBMIT_REVIEW', 'DRAFT', 'PENDING_REVIEW', 0, 1, 0, NULL,
    'ENTERPRISE', 2003, 'demo-job-31007-submit',
    DATE_SUB(@job_demo_now, INTERVAL 7 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32018);

INSERT INTO job_event_record
    (id, job_id, event_type, before_status, after_status,
     job_version_before, job_version_after, content_version, reason,
     operator_principal_type, operator_principal_id, trace_id, occurred_at)
SELECT
    32019, 31007, 'APPROVE', 'PENDING_REVIEW', 'PUBLISHED', 1, 2, 0, NULL,
    'ADMIN', 3001, 'demo-job-31007-approve',
    DATE_SUB(@job_demo_now, INTERVAL 5 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_event_record WHERE id = 32019);
