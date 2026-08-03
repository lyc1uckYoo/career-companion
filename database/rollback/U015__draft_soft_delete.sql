ALTER TABLE system_announcement
    DROP FOREIGN KEY fk_announcement_delete_actor,
    DROP INDEX idx_announcement_deleted,
    DROP COLUMN deleted_by,
    DROP COLUMN deleted_at;

ALTER TABLE job_position
    DROP FOREIGN KEY fk_job_archive_actor,
    DROP INDEX idx_job_archive,
    DROP COLUMN archived_by,
    DROP COLUMN archived_at;
