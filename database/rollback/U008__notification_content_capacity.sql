-- TASK-0029A local development rollback.
-- Notification facts are immutable. The first atomic ALTER deliberately
-- rejects rollback when any raw value cannot fit VARCHAR(1000); no content is
-- truncated, deleted or rewritten.

ALTER TABLE notification
    ADD CONSTRAINT chk_notification_content_u008_raw_guard
        CHECK (CHAR_LENGTH(content) <= 1000);

ALTER TABLE notification
    DROP CHECK chk_notification_content,
    DROP CHECK chk_notification_content_u008_raw_guard,
    MODIFY COLUMN content VARCHAR(1000) NOT NULL,
    ADD CONSTRAINT chk_notification_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 1000);
