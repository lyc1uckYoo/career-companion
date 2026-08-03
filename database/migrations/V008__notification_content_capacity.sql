-- TASK-0029A / MySQL 8.0
-- Aligns durable Notification content with the full 2000-code-point
-- SystemAnnouncement snapshot contract. V007 remains immutable.

ALTER TABLE notification
    DROP CHECK chk_notification_content,
    MODIFY COLUMN content VARCHAR(2000) NOT NULL,
    ADD CONSTRAINT chk_notification_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 2000);
