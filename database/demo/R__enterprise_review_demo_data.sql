-- TASK-0013 local-only deterministic Company and enterprise review data.
-- Run after V001..V004 and R__identity_demo_data.sql.
-- Public demo password for the two additional accounts: LocalDemo123!
-- The password hash is inserted once and is never replaced on rerun.

INSERT INTO company
    (id, name, logo_url, industry, city, address, website_url, recruitment_url,
     scale_code, description, review_status, profile_version, submitted_at,
     created_at, updated_at)
VALUES
    (21001, '星途人才科技', NULL, '互联网', '上海', '上海市浦东新区演示路1号',
     'https://enterprise-demo.example.test',
     'https://enterprise-demo.example.test/careers',
     3, '面向本地联调的企业资料与审核流程演示公司。',
     'DRAFT', 0, NULL,
     '2026-01-01 09:00:00.000', '2026-01-01 09:00:00.000')
ON DUPLICATE KEY UPDATE
    name = IF(
        EXISTS (
            SELECT 1
            FROM enterprise_account
            WHERE id = 2001
              AND username = 'demo'
              AND company_id = 21001
        ),
        VALUES(name),
        NULL
    ),
    logo_url = VALUES(logo_url),
    industry = VALUES(industry),
    city = VALUES(city),
    address = VALUES(address),
    website_url = VALUES(website_url),
    recruitment_url = VALUES(recruitment_url),
    scale_code = VALUES(scale_code),
    description = VALUES(description),
    review_status = VALUES(review_status),
    profile_version = VALUES(profile_version),
    submitted_at = VALUES(submitted_at),
    created_at = VALUES(created_at),
    updated_at = VALUES(updated_at);

INSERT INTO company
    (id, name, logo_url, industry, city, address, website_url, recruitment_url,
     scale_code, description, review_status, profile_version, submitted_at,
     created_at, updated_at)
VALUES
    (21002, '远航智能科技', NULL, '人工智能', '深圳', '深圳市南山区演示路2号',
     'https://enterprise-active.example.test',
     'https://enterprise-active.example.test/jobs',
     4, '已通过管理员审核的企业资料演示数据。',
     'APPROVED', 0, '2026-01-02 10:00:00.000',
     '2026-01-02 09:00:00.000', '2026-01-02 10:30:00.000'),
    (21003, '云杉数据服务', NULL, '企业服务', '杭州', '杭州市余杭区演示路3号',
     'https://enterprise-rejected.example.test',
     'https://enterprise-rejected.example.test/careers',
     2, '保留最近拒绝记录、等待实际修改后重新提交的企业。',
     'REJECTED', 0, '2026-01-03 09:30:00.000',
     '2026-01-03 09:00:00.000', '2026-01-03 10:00:00.000')
ON DUPLICATE KEY UPDATE
    name = IF(
        (id = 21002 AND EXISTS (
            SELECT 1
            FROM enterprise_account
            WHERE id = 2002
              AND username = 'enterprise-active'
              AND company_id = 21002
        ))
        OR
        (id = 21003 AND EXISTS (
            SELECT 1
            FROM enterprise_account
            WHERE id = 2003
              AND username = 'enterprise-rejected'
              AND company_id = 21003
        )),
        VALUES(name),
        NULL
    ),
    logo_url = VALUES(logo_url),
    industry = VALUES(industry),
    city = VALUES(city),
    address = VALUES(address),
    website_url = VALUES(website_url),
    recruitment_url = VALUES(recruitment_url),
    scale_code = VALUES(scale_code),
    description = VALUES(description),
    review_status = VALUES(review_status),
    profile_version = VALUES(profile_version),
    submitted_at = VALUES(submitted_at),
    created_at = VALUES(created_at),
    updated_at = VALUES(updated_at);

INSERT INTO enterprise_account
    (id, username, password_hash, password_algorithm, company_id,
     legacy_chat_user_id, status, created_at, updated_at)
VALUES
    (2002, 'enterprise-active',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', 21002, NULL, 'ACTIVE',
     '2026-01-02 09:00:00.000', '2026-01-02 10:30:00.000'),
    (2003, 'enterprise-rejected',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', 21003, NULL, 'PENDING_REVIEW',
     '2026-01-03 09:00:00.000', '2026-01-03 10:00:00.000')
ON DUPLICATE KEY UPDATE
    password_hash = IF(
        id = VALUES(id)
            AND username = VALUES(username)
            AND company_id = VALUES(company_id),
        password_hash,
        NULL
    ),
    status = VALUES(status),
    created_at = VALUES(created_at),
    updated_at = VALUES(updated_at);

INSERT INTO enterprise_review_record
    (id, company_id, submitted_profile_version, before_status, after_status,
     decision, reason, reviewer_principal_type, reviewer_principal_id,
     trace_id, reviewed_at)
SELECT
    22001, 21003, 0, 'PENDING_REVIEW', 'REJECTED',
    'REJECT', '招聘主页链接与企业介绍需要补充后重新提交。', 'ADMIN', 3001,
    'demo-enterprise-review-rejected', '2026-01-03 10:00:00.000'
WHERE NOT EXISTS (
    SELECT 1
    FROM enterprise_review_record
    WHERE id = 22001
);
