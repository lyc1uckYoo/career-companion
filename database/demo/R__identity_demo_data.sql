-- TASK-0005 local-only demo identities.
-- Public demo password for all three accounts: LocalDemo123!
-- BCrypt cost 10. Never reuse this credential outside local development.

INSERT INTO applicant_account
    (id, username, password_hash, password_algorithm, nickname, phone, email, status)
VALUES
    (1001, 'demo',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', '演示求职者', '13800000001', 'applicant.demo@example.test', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    password_hash = IF(
        id = VALUES(id) AND username = VALUES(username),
        password_hash,
        NULL
    );

-- V004 makes enterprise_account.company_id mandatory. Keep this identity
-- script usable both before and after V004: when Company exists, create the
-- fixed demo owner first; on a V001-only schema the prepared no-op is used.
SET @cc_company_table_exists = (
    SELECT COUNT(*)
    FROM information_schema.tables
    WHERE table_schema = DATABASE()
      AND table_name = 'company'
);
SET @cc_identity_company_sql = IF(
    @cc_company_table_exists = 1,
    'INSERT INTO company (id, name, review_status, profile_version) VALUES (21001, ''演示企业'', ''DRAFT'', 0) ON DUPLICATE KEY UPDATE id = IF(EXISTS (SELECT 1 FROM enterprise_account WHERE id = 2001 AND username = ''demo'' AND company_id = 21001), id, NULL)',
    'SET @cc_identity_company_noop = 1'
);
PREPARE cc_identity_company_statement FROM @cc_identity_company_sql;
EXECUTE cc_identity_company_statement;
DEALLOCATE PREPARE cc_identity_company_statement;

INSERT INTO enterprise_account
    (id, username, password_hash, password_algorithm, company_id, legacy_chat_user_id, status)
VALUES
    (2001, 'demo',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
     'BCRYPT', 21001, 92001001, 'PENDING_REVIEW')
ON DUPLICATE KEY UPDATE
    password_hash = IF(
        id = VALUES(id)
            AND username = VALUES(username)
            AND (company_id = VALUES(company_id) OR company_id IS NULL),
        password_hash,
        NULL
    );

INSERT INTO admin_account
    (id, username, password_hash, password_algorithm, nickname, role_code, status, email)
VALUES
    (3001, 'demo',
     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
    'BCRYPT', '演示管理员', 'SUPER_ADMIN', 'ACTIVE', 'admin.demo@example.test')
ON DUPLICATE KEY UPDATE
    password_hash = IF(
        id = VALUES(id) AND username = VALUES(username),
        password_hash,
        NULL
    ),
    role_code = IF(
        id = VALUES(id) AND username = VALUES(username),
        VALUES(role_code),
        NULL
    );

INSERT INTO legacy_identity_mapping
    (source_system, source_table, source_id, principal_type, principal_id,
     migration_status, credential_state, migrated_at)
VALUES
    ('CAREER_COMPANION', 'user', 1001, 'USER', 1001,
     'MIGRATED', 'BCRYPT', CURRENT_TIMESTAMP(3)),
    ('CAREER_COMPANION', 'enterprise_user', 2001, 'ENTERPRISE', 2001,
     'MIGRATED', 'BCRYPT', CURRENT_TIMESTAMP(3)),
    ('CAREER_COMPANION', 'admin_account', 3001, 'ADMIN', 3001,
     'MIGRATED', 'BCRYPT', CURRENT_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE
    credential_state = IF(
        principal_type = VALUES(principal_type) AND principal_id = VALUES(principal_id),
        credential_state,
        NULL
    );
