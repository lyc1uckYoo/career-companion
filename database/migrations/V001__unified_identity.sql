-- TASK-0005 / MySQL 8.0
-- Caller must select an explicit empty target database before execution.

CREATE TABLE applicant_account
(
    id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '求职者主体ID',
    username           VARCHAR(64)  NOT NULL COMMENT '求职者类型内唯一用户名',
    password_hash      VARCHAR(255) NOT NULL COMMENT 'BCrypt或待升级的旧MD5摘要',
    password_algorithm VARCHAR(16)  NOT NULL DEFAULT 'BCRYPT' COMMENT 'BCRYPT/LEGACY_MD5',
    nickname           VARCHAR(64)  NOT NULL,
    avatar_url         VARCHAR(512)          DEFAULT NULL,
    phone              VARCHAR(32)           DEFAULT NULL,
    email              VARCHAR(128)          DEFAULT NULL,
    status             VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    version            INT UNSIGNED NOT NULL DEFAULT 0,
    created_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_applicant_username (username),
    UNIQUE KEY uk_applicant_phone (phone),
    UNIQUE KEY uk_applicant_email (email),
    CONSTRAINT chk_applicant_password_algorithm
        CHECK (password_algorithm IN ('BCRYPT', 'LEGACY_MD5')),
    CONSTRAINT chk_applicant_password_shape
        CHECK (
            (password_algorithm = 'BCRYPT'
                AND password_hash REGEXP '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$')
            OR
            (password_algorithm = 'LEGACY_MD5'
                AND password_hash REGEXP '^[0-9a-fA-F]{32}$')
        ),
    CONSTRAINT chk_applicant_status
        CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '求职者账号';

CREATE TABLE enterprise_account
(
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '企业主体ID',
    username            VARCHAR(64)  NOT NULL COMMENT '企业类型内唯一用户名',
    password_hash       VARCHAR(255) NOT NULL COMMENT 'BCrypt或待升级的旧MD5摘要',
    password_algorithm  VARCHAR(16)  NOT NULL DEFAULT 'BCRYPT' COMMENT 'BCRYPT/LEGACY_MD5',
    company_id          BIGINT                DEFAULT NULL COMMENT '公司表建立后补充外键',
    legacy_chat_user_id BIGINT                DEFAULT NULL COMMENT '仅用于旧通信数据迁移',
    status              VARCHAR(24)  NOT NULL DEFAULT 'PENDING_REVIEW' COMMENT 'PENDING_REVIEW/ACTIVE/DISABLED',
    version             INT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_enterprise_username (username),
    UNIQUE KEY uk_enterprise_legacy_chat_user (legacy_chat_user_id),
    KEY idx_enterprise_company_status (company_id, status),
    CONSTRAINT chk_enterprise_password_algorithm
        CHECK (password_algorithm IN ('BCRYPT', 'LEGACY_MD5')),
    CONSTRAINT chk_enterprise_password_shape
        CHECK (
            (password_algorithm = 'BCRYPT'
                AND password_hash REGEXP '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$')
            OR
            (password_algorithm = 'LEGACY_MD5'
                AND password_hash REGEXP '^[0-9a-fA-F]{32}$')
        ),
    CONSTRAINT chk_enterprise_status
        CHECK (status IN ('PENDING_REVIEW', 'ACTIVE', 'DISABLED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '企业登录账号';

CREATE TABLE admin_account
(
    id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '管理员主体ID',
    username           VARCHAR(64)  NOT NULL COMMENT '管理员类型内唯一用户名',
    password_hash      VARCHAR(255) NOT NULL COMMENT '仅允许BCrypt',
    password_algorithm VARCHAR(16)  NOT NULL DEFAULT 'BCRYPT',
    nickname           VARCHAR(64)  NOT NULL,
    role_code          VARCHAR(32)  NOT NULL DEFAULT 'ADMIN' COMMENT 'SUPER_ADMIN/ADMIN',
    status             VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    phone              VARCHAR(32)           DEFAULT NULL,
    email              VARCHAR(128)          DEFAULT NULL,
    last_login_at      DATETIME(3)           DEFAULT NULL,
    last_login_ip      VARCHAR(45)            DEFAULT NULL,
    version            INT UNSIGNED NOT NULL DEFAULT 0,
    created_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_username (username),
    UNIQUE KEY uk_admin_phone (phone),
    UNIQUE KEY uk_admin_email (email),
    CONSTRAINT chk_admin_password_algorithm
        CHECK (password_algorithm = 'BCRYPT'),
    CONSTRAINT chk_admin_password_shape
        CHECK (password_hash REGEXP '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$'),
    CONSTRAINT chk_admin_role
        CHECK (role_code IN ('SUPER_ADMIN', 'ADMIN')),
    CONSTRAINT chk_admin_status
        CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '统一管理员账号';

CREATE TABLE legacy_identity_mapping
(
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    source_system     VARCHAR(32)  NOT NULL COMMENT 'CAREER_COMPANION/RAGENT',
    source_table      VARCHAR(64)  NOT NULL,
    source_id         BIGINT       NOT NULL,
    principal_type    VARCHAR(16)  NOT NULL COMMENT 'USER/ENTERPRISE/ADMIN',
    principal_id      BIGINT       NOT NULL,
    migration_status  VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/MIGRATED/CONFLICT',
    credential_state  VARCHAR(24)  NOT NULL COMMENT 'BCRYPT/LEGACY_MD5/RESET_REQUIRED',
    conflict_reason   VARCHAR(512)          DEFAULT NULL,
    migrated_at       DATETIME(3)           DEFAULT NULL,
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_legacy_identity_source (source_system, source_table, source_id),
    KEY idx_legacy_identity_target (principal_type, principal_id),
    KEY idx_legacy_identity_status (migration_status, source_system),
    CONSTRAINT chk_legacy_source_system
        CHECK (source_system IN ('CAREER_COMPANION', 'RAGENT')),
    CONSTRAINT chk_legacy_source_table
        CHECK (source_table IN ('user', 'enterprise_user', 'admin_account', 't_user')),
    CONSTRAINT chk_legacy_source_ownership
        CHECK (
            (source_system = 'CAREER_COMPANION'
                AND source_table IN ('user', 'enterprise_user', 'admin_account'))
            OR
            (source_system = 'RAGENT' AND source_table = 't_user')
        ),
    CONSTRAINT chk_legacy_principal_type
        CHECK (principal_type IN ('USER', 'ENTERPRISE', 'ADMIN')),
    CONSTRAINT chk_legacy_principal_mapping
        CHECK (
            (source_table = 'user' AND principal_type = 'USER')
            OR
            (source_table = 'enterprise_user' AND principal_type = 'ENTERPRISE')
            OR
            (source_table = 'admin_account' AND principal_type = 'ADMIN')
            OR
            (source_table = 't_user' AND principal_type IN ('USER', 'ADMIN'))
        ),
    CONSTRAINT chk_legacy_migration_status
        CHECK (migration_status IN ('PENDING', 'MIGRATED', 'CONFLICT')),
    CONSTRAINT chk_legacy_credential_state
        CHECK (credential_state IN ('BCRYPT', 'LEGACY_MD5', 'RESET_REQUIRED')),
    CONSTRAINT chk_legacy_ragent_credential
        CHECK (
            source_system <> 'RAGENT'
            OR credential_state = 'RESET_REQUIRED'
        ),
    CONSTRAINT chk_legacy_conflict_reason
        CHECK (
            (migration_status = 'CONFLICT' AND conflict_reason IS NOT NULL)
            OR
            (migration_status <> 'CONFLICT' AND conflict_reason IS NULL)
        ),
    CONSTRAINT chk_legacy_migrated_at
        CHECK (
            (migration_status = 'MIGRATED' AND migrated_at IS NOT NULL)
            OR
            (migration_status <> 'MIGRATED' AND migrated_at IS NULL)
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '旧账号到统一主体的审计映射';
