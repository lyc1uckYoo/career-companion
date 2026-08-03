-- TASK-0023 local development rollback.
-- Export applications, resume snapshots and immutable events first when their
-- facts must be retained. V001-V005 objects are deliberately preserved.

DROP TRIGGER IF EXISTS trg_application_snapshot_no_update;
DROP TRIGGER IF EXISTS trg_application_snapshot_no_delete;
DROP TRIGGER IF EXISTS trg_application_event_no_update;
DROP TRIGGER IF EXISTS trg_application_event_no_delete;
DROP TABLE IF EXISTS application_event_record;
DROP TABLE IF EXISTS application_resume_snapshot;
DROP TABLE IF EXISTS job_application;

-- Remove only TASK-0023 local demo fixtures. The ID/owner and ID/username pairs
-- must both match so rollback cannot delete unrelated records that merely reuse
-- one side of a fixture key.
DELETE FROM applicant_resume
WHERE (id, applicant_id) IN (
    (11011, 1011),
    (11012, 1012),
    (11013, 1013),
    (11014, 1014),
    (11015, 1015),
    (11016, 1016)
);

DELETE FROM applicant_account
WHERE (id, username) IN (
    (1011, 'application-submitted'),
    (1012, 'application-screening'),
    (1013, 'application-interview'),
    (1014, 'application-offer'),
    (1015, 'application-rejected'),
    (1016, 'application-withdrawn')
);
