-- TASK-0028 / MySQL 8.0
-- Establishes interview schedules and immutable events, durable recipient
-- notifications, and system announcements with immutable ADMIN audit events.
-- Historical source rows are deliberately not imported.

CREATE TABLE interview_schedule
(
    id                    BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Interview ID',
    application_id        BIGINT       NOT NULL,
    applicant_id          BIGINT       NOT NULL,
    company_id            BIGINT       NOT NULL,
    job_id                BIGINT       NOT NULL,
    round_no               INT UNSIGNED NOT NULL,
    method                 VARCHAR(16)  NOT NULL,
    scheduled_start_at     DATETIME(3)  NOT NULL COMMENT 'UTC instant',
    duration_minutes       SMALLINT UNSIGNED NOT NULL DEFAULT 60,
    location_details       VARCHAR(512) NOT NULL,
    enterprise_note        VARCHAR(500)          DEFAULT NULL,
    status                 VARCHAR(16)  NOT NULL DEFAULT 'SCHEDULED',
    applicant_response     VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    version                BIGINT UNSIGNED NOT NULL DEFAULT 0,
    terminal_at            DATETIME(3)           DEFAULT NULL,
    created_at             DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at             DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    active_application_id  BIGINT GENERATED ALWAYS AS (
        CASE
            WHEN status = 'SCHEDULED' THEN application_id
            ELSE NULL
        END
    ) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_interview_application_round (application_id, round_no),
    UNIQUE KEY uk_interview_active_application (active_application_id),
    KEY idx_interview_applicant_time
        (applicant_id, scheduled_start_at DESC, id DESC),
    KEY idx_interview_applicant_status
        (applicant_id, status, scheduled_start_at DESC, id DESC),
    KEY idx_interview_company_time
        (company_id, scheduled_start_at DESC, id DESC),
    KEY idx_interview_company_filter
        (company_id, status, method, scheduled_start_at, id),
    CONSTRAINT fk_interview_application
        FOREIGN KEY (application_id) REFERENCES job_application (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_interview_applicant
        FOREIGN KEY (applicant_id) REFERENCES applicant_account (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_interview_company
        FOREIGN KEY (company_id) REFERENCES company (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_interview_job
        FOREIGN KEY (job_id) REFERENCES job_position (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_interview_round
        CHECK (round_no > 0),
    CONSTRAINT chk_interview_method
        CHECK (method IN ('ONLINE', 'OFFLINE')),
    CONSTRAINT chk_interview_duration
        CHECK (duration_minutes BETWEEN 15 AND 480),
    CONSTRAINT chk_interview_location
        CHECK (
            CHAR_LENGTH(TRIM(location_details)) BETWEEN 1 AND 512
        ),
    CONSTRAINT chk_interview_enterprise_note
        CHECK (
            enterprise_note IS NULL
            OR CHAR_LENGTH(TRIM(enterprise_note)) BETWEEN 1 AND 500
        ),
    CONSTRAINT chk_interview_status
        CHECK (
            status IN (
                'SCHEDULED',
                'COMPLETED',
                'CANCELLED',
                'NO_SHOW'
            )
        ),
    CONSTRAINT chk_interview_response
        CHECK (
            applicant_response IN ('PENDING', 'CONFIRMED', 'DECLINED')
        ),
    CONSTRAINT chk_interview_status_response
        CHECK (
            (
                status = 'SCHEDULED'
                AND applicant_response IN ('PENDING', 'CONFIRMED')
            )
            OR (
                status <> 'SCHEDULED'
                AND (
                    applicant_response IN ('PENDING', 'CONFIRMED')
                    OR (
                        status = 'CANCELLED'
                        AND applicant_response = 'DECLINED'
                    )
                )
            )
        ),
    CONSTRAINT chk_interview_terminal
        CHECK (
            (
                status = 'SCHEDULED'
                AND terminal_at IS NULL
            )
            OR (
                status <> 'SCHEDULED'
                AND terminal_at IS NOT NULL
            )
        ),
    CONSTRAINT chk_interview_time_order
        CHECK (
            updated_at >= created_at
            AND (
                terminal_at IS NULL
                OR terminal_at >= created_at
            )
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Application 独立多轮面试排期当前事实';

CREATE TABLE interview_event_record
(
    id                    BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Interview event ID',
    interview_id          BIGINT       NOT NULL,
    action                VARCHAR(24)  NOT NULL,
    before_status         VARCHAR(16)           DEFAULT NULL,
    after_status          VARCHAR(16)  NOT NULL,
    before_response       VARCHAR(16)           DEFAULT NULL,
    after_response        VARCHAR(16)  NOT NULL,
    before_version        BIGINT UNSIGNED       DEFAULT NULL,
    after_version         BIGINT UNSIGNED NOT NULL,
    scheduled_start_at    DATETIME(3)  NOT NULL,
    duration_minutes      SMALLINT UNSIGNED NOT NULL,
    method                VARCHAR(16)  NOT NULL,
    location_details      VARCHAR(512) NOT NULL,
    enterprise_note       VARCHAR(500)          DEFAULT NULL,
    actor_type            VARCHAR(16)  NOT NULL,
    actor_id              BIGINT                DEFAULT NULL,
    reason                VARCHAR(500)          DEFAULT NULL,
    occurred_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    trace_id              VARCHAR(64)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_interview_event_version (interview_id, after_version),
    KEY idx_interview_event_time
        (interview_id, occurred_at ASC, id ASC),
    KEY idx_interview_event_actor
        (actor_type, actor_id, occurred_at DESC, id DESC),
    CONSTRAINT fk_interview_event_interview
        FOREIGN KEY (interview_id) REFERENCES interview_schedule (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_interview_event_action
        CHECK (
            action IN (
                'SCHEDULE',
                'RESCHEDULE',
                'CONFIRM',
                'DECLINE',
                'COMPLETE',
                'CANCEL',
                'MARK_NO_SHOW',
                'AUTO_CANCEL'
            )
        ),
    CONSTRAINT chk_interview_event_statuses
        CHECK (
            (
                before_status IS NULL
                OR before_status IN (
                    'SCHEDULED',
                    'COMPLETED',
                    'CANCELLED',
                    'NO_SHOW'
                )
            )
            AND after_status IN (
                'SCHEDULED',
                'COMPLETED',
                'CANCELLED',
                'NO_SHOW'
            )
        ),
    CONSTRAINT chk_interview_event_responses
        CHECK (
            (
                before_response IS NULL
                OR before_response IN ('PENDING', 'CONFIRMED', 'DECLINED')
            )
            AND after_response IN ('PENDING', 'CONFIRMED', 'DECLINED')
        ),
    CONSTRAINT chk_interview_event_versions
        CHECK (
            (
                action = 'SCHEDULE'
                AND before_version IS NULL
                AND after_version = 0
            )
            OR (
                action <> 'SCHEDULE'
                AND before_version IS NOT NULL
                AND after_version = before_version + 1
            )
        ),
    CONSTRAINT chk_interview_event_transition
        CHECK (
            (
                action = 'SCHEDULE'
                AND before_status IS NULL
                AND before_response IS NULL
                AND after_status = 'SCHEDULED'
                AND after_response = 'PENDING'
            )
            OR (
                action = 'RESCHEDULE'
                AND before_status = 'SCHEDULED'
                AND before_response IN ('PENDING', 'CONFIRMED')
                AND after_status = 'SCHEDULED'
                AND after_response = 'PENDING'
            )
            OR (
                action = 'CONFIRM'
                AND before_status = 'SCHEDULED'
                AND before_response = 'PENDING'
                AND after_status = 'SCHEDULED'
                AND after_response = 'CONFIRMED'
            )
            OR (
                action = 'DECLINE'
                AND before_status = 'SCHEDULED'
                AND before_response IN ('PENDING', 'CONFIRMED')
                AND after_status = 'CANCELLED'
                AND after_response = 'DECLINED'
            )
            OR (
                action = 'COMPLETE'
                AND before_status = 'SCHEDULED'
                AND before_response IN ('PENDING', 'CONFIRMED')
                AND after_status = 'COMPLETED'
                AND after_response = before_response
            )
            OR (
                action = 'CANCEL'
                AND before_status = 'SCHEDULED'
                AND before_response IN ('PENDING', 'CONFIRMED')
                AND after_status = 'CANCELLED'
                AND after_response = before_response
            )
            OR (
                action = 'MARK_NO_SHOW'
                AND before_status = 'SCHEDULED'
                AND before_response IN ('PENDING', 'CONFIRMED')
                AND after_status = 'NO_SHOW'
                AND after_response = before_response
            )
            OR (
                action = 'AUTO_CANCEL'
                AND before_status = 'SCHEDULED'
                AND before_response IN ('PENDING', 'CONFIRMED')
                AND after_status = 'CANCELLED'
                AND after_response = before_response
            )
        ),
    CONSTRAINT chk_interview_event_actor
        CHECK (
            (
                actor_type IN ('USER', 'ENTERPRISE')
                AND actor_id IS NOT NULL
                AND actor_id > 0
            )
            OR (
                actor_type = 'SYSTEM'
                AND actor_id IS NULL
            )
        ),
    CONSTRAINT chk_interview_event_actor_action
        CHECK (
            (
                action IN (
                    'SCHEDULE',
                    'RESCHEDULE',
                    'COMPLETE',
                    'CANCEL',
                    'MARK_NO_SHOW'
                )
                AND actor_type = 'ENTERPRISE'
            )
            OR (
                action IN ('CONFIRM', 'DECLINE')
                AND actor_type = 'USER'
            )
            OR (
                action = 'AUTO_CANCEL'
                AND actor_type = 'SYSTEM'
            )
        ),
    CONSTRAINT chk_interview_event_reason
        CHECK (
            (
                action = 'DECLINE'
                AND (
                    reason IS NULL
                    OR CHAR_LENGTH(TRIM(reason)) BETWEEN 1 AND 500
                )
            )
            OR (
                action = 'CANCEL'
                AND reason IS NOT NULL
                AND CHAR_LENGTH(TRIM(reason)) BETWEEN 2 AND 500
            )
            OR (
                action = 'AUTO_CANCEL'
                AND reason IN (
                    'APPLICATION_OFFERED',
                    'APPLICATION_REJECTED',
                    'APPLICATION_WITHDRAWN'
                )
            )
            OR (
                action NOT IN ('DECLINE', 'CANCEL', 'AUTO_CANCEL')
                AND reason IS NULL
            )
        ),
    CONSTRAINT chk_interview_event_snapshot
        CHECK (
            duration_minutes BETWEEN 15 AND 480
            AND method IN ('ONLINE', 'OFFLINE')
            AND CHAR_LENGTH(TRIM(location_details)) BETWEEN 1 AND 512
            AND (
                enterprise_note IS NULL
                OR CHAR_LENGTH(TRIM(enterprise_note)) BETWEEN 1 AND 500
            )
        ),
    CONSTRAINT chk_interview_event_trace
        CHECK (CHAR_LENGTH(TRIM(trace_id)) BETWEEN 1 AND 64)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '不可变面试排期领域事件与每版本快照';

CREATE TABLE notification
(
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Notification ID',
    recipient_type      VARCHAR(16)  NOT NULL,
    recipient_id        BIGINT       NOT NULL,
    category            VARCHAR(16)  NOT NULL,
    type                VARCHAR(40)  NOT NULL,
    source_type         VARCHAR(32)  NOT NULL,
    source_id           BIGINT       NOT NULL,
    source_version      BIGINT UNSIGNED NOT NULL,
    dedupe_key          CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    title               VARCHAR(100) NOT NULL,
    content             VARCHAR(1000) NOT NULL,
    action_kind         VARCHAR(24)  NOT NULL,
    action_resource_id  BIGINT                DEFAULT NULL,
    read_at             DATETIME(3)           DEFAULT NULL,
    archived_at         DATETIME(3)           DEFAULT NULL,
    withdrawn_at        DATETIME(3)           DEFAULT NULL,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_dedupe (dedupe_key),
    KEY idx_notification_recipient_list
        (
            recipient_type,
            recipient_id,
            archived_at,
            withdrawn_at,
            created_at DESC,
            id DESC
        ),
    KEY idx_notification_recipient_unread
        (
            recipient_type,
            recipient_id,
            read_at,
            archived_at,
            withdrawn_at,
            created_at DESC,
            id DESC
        ),
    KEY idx_notification_source
        (source_type, source_id, source_version),
    CONSTRAINT chk_notification_recipient
        CHECK (
            recipient_type IN ('USER', 'ENTERPRISE')
            AND recipient_id > 0
        ),
    CONSTRAINT chk_notification_category
        CHECK (category IN ('APPLICATION', 'INTERVIEW', 'SYSTEM')),
    CONSTRAINT chk_notification_type_source
        CHECK (
            (
                category = 'APPLICATION'
                AND type IN (
                    'NEW_APPLICATION',
                    'APPLICATION_SCREENING',
                    'APPLICATION_INTERVIEW_STAGE',
                    'APPLICATION_OFFER',
                    'APPLICATION_REJECTED',
                    'APPLICATION_WITHDRAWN'
                )
                AND source_type = 'APPLICATION_EVENT'
                AND action_kind = 'APPLICATION_DETAIL'
            )
            OR (
                category = 'INTERVIEW'
                AND type IN (
                    'INTERVIEW_SCHEDULED',
                    'INTERVIEW_RESCHEDULED',
                    'INTERVIEW_CONFIRMED',
                    'INTERVIEW_DECLINED',
                    'INTERVIEW_COMPLETED',
                    'INTERVIEW_CANCELLED',
                    'INTERVIEW_NO_SHOW',
                    'INTERVIEW_AUTO_CANCELLED'
                )
                AND source_type = 'INTERVIEW_EVENT'
                AND action_kind = 'INTERVIEW_DETAIL'
            )
            OR (
                category = 'SYSTEM'
                AND type = 'SYSTEM_ANNOUNCEMENT'
                AND source_type = 'SYSTEM_ANNOUNCEMENT'
                AND action_kind = 'NONE'
            )
        ),
    CONSTRAINT chk_notification_source
        CHECK (
            source_id > 0
            AND source_version >= 0
        ),
    CONSTRAINT chk_notification_dedupe
        CHECK (dedupe_key REGEXP '^[0-9a-f]{64}$'),
    CONSTRAINT chk_notification_title
        CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 100),
    CONSTRAINT chk_notification_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 1000),
    CONSTRAINT chk_notification_action_resource
        CHECK (
            (
                action_kind = 'NONE'
                AND action_resource_id IS NULL
            )
            OR (
                action_kind IN (
                    'APPLICATION_DETAIL',
                    'INTERVIEW_DETAIL'
                )
                AND action_resource_id IS NOT NULL
                AND action_resource_id > 0
            )
        ),
    CONSTRAINT chk_notification_state_times
        CHECK (
            (read_at IS NULL OR read_at >= created_at)
            AND (archived_at IS NULL OR archived_at >= created_at)
            AND (
                withdrawn_at IS NULL
                OR (
                    category = 'SYSTEM'
                    AND withdrawn_at >= created_at
                )
            )
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'USER/ENTERPRISE 持久通知收件事实';

CREATE TABLE system_announcement
(
    id                   BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Announcement ID',
    title                VARCHAR(100) NOT NULL,
    content              VARCHAR(2000) NOT NULL,
    audience_type        VARCHAR(24)  NOT NULL,
    target_principal_id  BIGINT                DEFAULT NULL,
    status               VARCHAR(16)  NOT NULL DEFAULT 'DRAFT',
    version              BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_by           BIGINT       NOT NULL,
    created_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    published_at         DATETIME(3)           DEFAULT NULL,
    withdrawn_at         DATETIME(3)           DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_announcement_status_updated
        (status, updated_at DESC, id DESC),
    KEY idx_announcement_audience_status
        (audience_type, status, updated_at DESC, id DESC),
    CONSTRAINT fk_announcement_creator
        FOREIGN KEY (created_by) REFERENCES admin_account (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_announcement_title
        CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 2 AND 100),
    CONSTRAINT chk_announcement_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 2 AND 2000),
    CONSTRAINT chk_announcement_audience
        CHECK (
            (
                audience_type IN ('USER_ALL', 'ENTERPRISE_ALL', 'ALL')
                AND target_principal_id IS NULL
            )
            OR (
                audience_type IN ('USER_ONE', 'ENTERPRISE_ONE')
                AND target_principal_id IS NOT NULL
                AND target_principal_id > 0
            )
        ),
    CONSTRAINT chk_announcement_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'WITHDRAWN')),
    CONSTRAINT chk_announcement_times
        CHECK (
            updated_at >= created_at
            AND (
                (
                    status = 'DRAFT'
                    AND published_at IS NULL
                    AND withdrawn_at IS NULL
                )
                OR (
                    status = 'PUBLISHED'
                    AND published_at IS NOT NULL
                    AND published_at >= created_at
                    AND withdrawn_at IS NULL
                )
                OR (
                    status = 'WITHDRAWN'
                    AND published_at IS NOT NULL
                    AND withdrawn_at IS NOT NULL
                    AND published_at >= created_at
                    AND withdrawn_at >= published_at
                )
            )
        )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '管理员系统公告源';

CREATE TABLE system_announcement_event
(
    id                   BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Announcement event ID',
    announcement_id      BIGINT       NOT NULL,
    action               VARCHAR(16)  NOT NULL,
    before_status        VARCHAR(16)           DEFAULT NULL,
    after_status         VARCHAR(16)  NOT NULL,
    before_version       BIGINT UNSIGNED       DEFAULT NULL,
    after_version        BIGINT UNSIGNED NOT NULL,
    content_hash         CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    audience_type        VARCHAR(24)  NOT NULL,
    target_principal_id  BIGINT                DEFAULT NULL,
    actor_type           VARCHAR(16)  NOT NULL DEFAULT 'ADMIN',
    actor_id             BIGINT       NOT NULL,
    reason               VARCHAR(500)          DEFAULT NULL,
    occurred_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    trace_id             VARCHAR(64)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_announcement_event_version
        (announcement_id, after_version),
    KEY idx_announcement_event_time
        (announcement_id, occurred_at ASC, id ASC),
    KEY idx_announcement_event_actor
        (actor_id, occurred_at DESC, id DESC),
    CONSTRAINT fk_announcement_event_announcement
        FOREIGN KEY (announcement_id) REFERENCES system_announcement (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_announcement_event_actor
        FOREIGN KEY (actor_id) REFERENCES admin_account (id)
            ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_announcement_event_action
        CHECK (action IN ('CREATE', 'UPDATE', 'PUBLISH', 'WITHDRAW')),
    CONSTRAINT chk_announcement_event_statuses
        CHECK (
            (
                before_status IS NULL
                OR before_status IN ('DRAFT', 'PUBLISHED', 'WITHDRAWN')
            )
            AND after_status IN ('DRAFT', 'PUBLISHED', 'WITHDRAWN')
        ),
    CONSTRAINT chk_announcement_event_versions
        CHECK (
            (
                action = 'CREATE'
                AND before_version IS NULL
                AND after_version = 0
            )
            OR (
                action <> 'CREATE'
                AND before_version IS NOT NULL
                AND after_version = before_version + 1
            )
        ),
    CONSTRAINT chk_announcement_event_transition
        CHECK (
            (
                action = 'CREATE'
                AND before_status IS NULL
                AND after_status = 'DRAFT'
            )
            OR (
                action = 'UPDATE'
                AND before_status = 'DRAFT'
                AND after_status = 'DRAFT'
            )
            OR (
                action = 'PUBLISH'
                AND before_status = 'DRAFT'
                AND after_status = 'PUBLISHED'
            )
            OR (
                action = 'WITHDRAW'
                AND before_status = 'PUBLISHED'
                AND after_status = 'WITHDRAWN'
            )
        ),
    CONSTRAINT chk_announcement_event_hash
        CHECK (content_hash REGEXP '^[0-9a-f]{64}$'),
    CONSTRAINT chk_announcement_event_audience
        CHECK (
            (
                audience_type IN ('USER_ALL', 'ENTERPRISE_ALL', 'ALL')
                AND target_principal_id IS NULL
            )
            OR (
                audience_type IN ('USER_ONE', 'ENTERPRISE_ONE')
                AND target_principal_id IS NOT NULL
                AND target_principal_id > 0
            )
        ),
    CONSTRAINT chk_announcement_event_actor
        CHECK (actor_type = 'ADMIN' AND actor_id > 0),
    CONSTRAINT chk_announcement_event_reason
        CHECK (
            (
                action = 'WITHDRAW'
                AND reason IS NOT NULL
                AND CHAR_LENGTH(TRIM(reason)) BETWEEN 2 AND 500
            )
            OR (
                action <> 'WITHDRAW'
                AND reason IS NULL
            )
        ),
    CONSTRAINT chk_announcement_event_trace
        CHECK (CHAR_LENGTH(TRIM(trace_id)) BETWEEN 1 AND 64)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '不可变管理员系统公告审计事件';

DELIMITER $$

CREATE TRIGGER trg_interview_event_no_update
    BEFORE UPDATE ON interview_event_record
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'interview event records are immutable';
END$$

CREATE TRIGGER trg_interview_event_no_delete
    BEFORE DELETE ON interview_event_record
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'interview event records are immutable';
END$$

CREATE TRIGGER trg_notification_guard_update
    BEFORE UPDATE ON notification
    FOR EACH ROW
BEGIN
    IF NOT (
        NEW.id <=> OLD.id
        AND NEW.recipient_type <=> OLD.recipient_type
        AND NEW.recipient_id <=> OLD.recipient_id
        AND NEW.category <=> OLD.category
        AND NEW.type <=> OLD.type
        AND NEW.source_type <=> OLD.source_type
        AND NEW.source_id <=> OLD.source_id
        AND NEW.source_version <=> OLD.source_version
        AND NEW.dedupe_key <=> OLD.dedupe_key
        AND NEW.title <=> OLD.title
        AND NEW.content <=> OLD.content
        AND NEW.action_kind <=> OLD.action_kind
        AND NEW.action_resource_id <=> OLD.action_resource_id
        AND NEW.created_at <=> OLD.created_at
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'notification facts are immutable';
    END IF;

    IF (
        (OLD.read_at IS NOT NULL AND NOT (NEW.read_at <=> OLD.read_at))
        OR (
            OLD.archived_at IS NOT NULL
            AND NOT (NEW.archived_at <=> OLD.archived_at)
        )
        OR (
            OLD.withdrawn_at IS NOT NULL
            AND NOT (NEW.withdrawn_at <=> OLD.withdrawn_at)
        )
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'notification state timestamps are monotonic';
    END IF;
END$$

CREATE TRIGGER trg_notification_no_delete
    BEFORE DELETE ON notification
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'notifications cannot be deleted';
END$$

CREATE TRIGGER trg_announcement_event_no_update
    BEFORE UPDATE ON system_announcement_event
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'announcement event records are immutable';
END$$

CREATE TRIGGER trg_announcement_event_no_delete
    BEFORE DELETE ON system_announcement_event
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'announcement event records are immutable';
END$$

DELIMITER ;
