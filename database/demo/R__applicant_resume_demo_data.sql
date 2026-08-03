-- TASK-0010 local-only deterministic resume aggregate.
-- Run after V001, V002, V003 and R__identity_demo_data.sql.

INSERT INTO applicant_resume
    (id, applicant_id, title, description, status, is_default, template_code,
     name, phone, email, target_position, avatar_url, completeness, version)
SELECT
    11001, id, '演示后端工程师简历', '用于本地简历聚合验收', 'ACTIVE', 1, 'BASIC_01',
    '演示求职者', '13800000001', 'applicant.demo@example.test', 'Java 后端工程师',
    NULL, 100, 0
FROM applicant_account
WHERE username = 'demo'
  AND status = 'ACTIVE'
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
    completeness = VALUES(completeness);

INSERT INTO resume_education
    (id, resume_id, school_name, major_name, degree, start_month, end_month,
     is_current, description, sort_order)
VALUES
    (11101, 11001, '演示大学', '计算机科学', '本科', '2022-09', '2026-06',
     0, '主修软件工程与数据库', 0)
ON DUPLICATE KEY UPDATE
    school_name = VALUES(school_name),
    major_name = VALUES(major_name),
    degree = VALUES(degree),
    start_month = VALUES(start_month),
    end_month = VALUES(end_month),
    is_current = VALUES(is_current),
    description = VALUES(description),
    sort_order = VALUES(sort_order);

INSERT INTO resume_experience
    (id, resume_id, company_name, position, employment_type, start_month,
     end_month, is_current, description, sort_order)
VALUES
    (11201, 11001, '演示科技', 'Java 实习生', 'INTERNSHIP', '2025-07',
     '2025-12', 0, '参与招聘平台后端开发', 0)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    position = VALUES(position),
    employment_type = VALUES(employment_type),
    start_month = VALUES(start_month),
    end_month = VALUES(end_month),
    is_current = VALUES(is_current),
    description = VALUES(description),
    sort_order = VALUES(sort_order);

INSERT INTO resume_skill
    (id, resume_id, skill_name, sort_order)
VALUES
    (11301, 11001, 'Java', 0),
    (11302, 11001, 'Spring Boot', 1),
    (11303, 11001, 'MySQL', 2)
ON DUPLICATE KEY UPDATE
    skill_name = VALUES(skill_name),
    sort_order = VALUES(sort_order);
