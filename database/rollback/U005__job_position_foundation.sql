-- TASK-0018 local development rollback.
-- Export JobPosition, tags and immutable events first when their facts must be
-- retained. V001-V004 objects are deliberately preserved.

DROP TRIGGER IF EXISTS trg_job_event_record_no_update;
DROP TRIGGER IF EXISTS trg_job_event_record_no_delete;
DROP TABLE IF EXISTS job_event_record;
DROP TABLE IF EXISTS job_position_tag;
DROP TABLE IF EXISTS job_position;
