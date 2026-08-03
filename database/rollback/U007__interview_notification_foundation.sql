-- TASK-0028 local development rollback.
-- Export V007 interview, notification and announcement facts first when they
-- must be retained. V001-V006 objects and data are deliberately preserved.

DROP TRIGGER IF EXISTS trg_interview_event_no_update;
DROP TRIGGER IF EXISTS trg_interview_event_no_delete;
DROP TRIGGER IF EXISTS trg_notification_guard_update;
DROP TRIGGER IF EXISTS trg_notification_no_delete;
DROP TRIGGER IF EXISTS trg_announcement_event_no_update;
DROP TRIGGER IF EXISTS trg_announcement_event_no_delete;

DROP TABLE IF EXISTS notification;
DROP TABLE IF EXISTS system_announcement_event;
DROP TABLE IF EXISTS system_announcement;
DROP TABLE IF EXISTS interview_event_record;
DROP TABLE IF EXISTS interview_schedule;
