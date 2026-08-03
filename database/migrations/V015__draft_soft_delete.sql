-- Recoverable, ownership-checked deletion for job and announcement drafts.

ALTER TABLE job_position
    ADD COLUMN archived_at DATETIME(3) DEFAULT NULL AFTER expires_at,
    ADD COLUMN archived_by BIGINT DEFAULT NULL AFTER archived_at,
    ADD KEY idx_job_archive (company_id, archived_at, id),
    ADD CONSTRAINT fk_job_archive_actor
        FOREIGN KEY (archived_by) REFERENCES enterprise_account (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT;

ALTER TABLE system_announcement
    ADD COLUMN deleted_at DATETIME(3) DEFAULT NULL AFTER withdrawn_at,
    ADD COLUMN deleted_by BIGINT DEFAULT NULL AFTER deleted_at,
    ADD KEY idx_announcement_deleted (deleted_at, id),
    ADD CONSTRAINT fk_announcement_delete_actor
        FOREIGN KEY (deleted_by) REFERENCES admin_account (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT;
