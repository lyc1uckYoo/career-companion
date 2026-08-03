-- TASK-0036 isolated-test rollback only. Every guard runs before any mutation.

CREATE TEMPORARY TABLE cc_u010_database_guard (
    database_name VARCHAR(64) NOT NULL,
    CONSTRAINT chk_u010_database CHECK (database_name = 'cc_task0036_it')
);
INSERT INTO cc_u010_database_guard (database_name) VALUES (DATABASE());
DROP TEMPORARY TABLE cc_u010_database_guard;

CREATE TEMPORARY TABLE cc_u010_fixture_guard (
    unexpected_count BIGINT NOT NULL,
    CONSTRAINT chk_u010_fixture CHECK (unexpected_count = 0)
);

INSERT INTO cc_u010_fixture_guard (unexpected_count)
SELECT
    (SELECT COUNT(*) FROM application_workspace
      WHERE application_id NOT IN (41001, 41002, 41003, 41004, 41005, 41006))
  + (SELECT ABS(COUNT(*) - 6) FROM application_workspace
      WHERE application_id IN (41001, 41002, 41003, 41004, 41005, 41006))
  + (SELECT COUNT(*) FROM application_workspace
      WHERE NOT (
            remark <=> CONCAT('TASK0036-DEMO-WORKSPACE-', application_id)
         )
         OR NOT (created_at <=> '2026-07-28 07:00:00.000')
         OR NOT (updated_at <=> '2026-07-28 07:00:00.000')
         OR NOT (
            (application_id = 41001
             AND reminder_at <=> '2099-01-10 09:00:00.000'
             AND recap_outcome IS NULL AND recap_completed_at IS NULL AND version = 1)
            OR
            (application_id = 41002 AND reminder_at IS NULL
             AND recap_outcome IS NULL AND recap_completed_at IS NULL AND version = 1)
            OR
            (application_id = 41003
             AND reminder_at <=> '2099-01-20 09:00:00.000'
             AND recap_outcome IS NULL AND recap_completed_at IS NULL AND version = 1)
            OR
            (application_id = 41004 AND reminder_at IS NULL
             AND recap_outcome <=> 'ONBOARDED'
             AND recap_completed_at <=> '2026-07-28 04:00:00.000'
             AND version = 2)
            OR
            (application_id = 41005 AND reminder_at IS NULL
             AND recap_outcome <=> 'COMPANY_REJECTED'
             AND recap_completed_at <=> '2026-07-28 05:00:00.000'
             AND version = 2)
            OR
            (application_id = 41006 AND reminder_at IS NULL
             AND recap_outcome <=> 'APPLICANT_DECLINED'
             AND recap_completed_at <=> '2026-07-28 06:00:00.000'
             AND version = 2)
         ))
  + (SELECT COUNT(*) FROM application_note
      WHERE id NOT IN (43001,43002,43003,43004,43005,43006,43007,43008))
  + (SELECT ABS(COUNT(*) - 8) FROM application_note
      WHERE id IN (43001,43002,43003,43004,43005,43006,43007,43008))
  + (SELECT COUNT(*) FROM application_note
      WHERE NOT (content <=> CONCAT('TASK0036-DEMO-NOTE-', id))
         OR NOT (version <=> 0)
         OR NOT (created_at <=> '2026-07-28 07:00:00.000')
         OR NOT (updated_at <=> '2026-07-28 07:00:00.000')
         OR NOT (
            (id IN (43001,43002) AND application_id = 41001)
            OR (id = 43003 AND application_id = 41002)
            OR (id IN (43004,43005) AND application_id = 41003)
            OR (id = 43006 AND application_id = 41004)
            OR (id = 43007 AND application_id = 41005)
            OR (id = 43008 AND application_id = 41006)
         ))
  + (SELECT COUNT(*) FROM operation_log
      WHERE id NOT IN (69001,69002,69003,69004,69005,69006))
  + (SELECT ABS(COUNT(*) - 6) FROM operation_log
      WHERE id IN (69001,69002,69003,69004,69005,69006))
  + (SELECT COUNT(*) FROM operation_log
      WHERE NOT (trace_id <=> CONCAT('task0036-demo-oplog-', id))
         OR NOT (result <=> 'SUCCESS')
         OR error_code IS NOT NULL
         OR NOT (duration_ms <=> 1)
         OR NOT (
            (id = 69001 AND actor_type = 'SYSTEM' AND actor_id IS NULL
             AND module = 'AUTH' AND action = 'APPLICANT_REGISTER'
             AND target_type <=> 'APPLICANT_ACCOUNT' AND target_id <=> 1011
             AND occurred_at <=> '2026-07-28 07:01:00.000')
            OR
            (id = 69002 AND actor_type = 'SYSTEM' AND actor_id IS NULL
             AND module = 'AUTH' AND action = 'ENTERPRISE_REGISTER'
             AND target_type <=> 'ENTERPRISE_ACCOUNT' AND target_id <=> 2001
             AND occurred_at <=> '2026-07-28 07:02:00.000')
            OR
            (id = 69003 AND actor_type = 'USER' AND actor_id <=> 1011
             AND module = 'APPLICATION_WORKSPACE' AND action = 'WORKSPACE_UPDATE'
             AND target_type <=> 'APPLICATION' AND target_id <=> 41001
             AND occurred_at <=> '2026-07-28 07:03:00.000')
            OR
            (id = 69004 AND actor_type = 'USER' AND actor_id <=> 1011
             AND module = 'APPLICATION_WORKSPACE' AND action = 'NOTE_CREATE'
             AND target_type <=> 'APPLICATION_NOTE' AND target_id <=> 43001
             AND occurred_at <=> '2026-07-28 07:04:00.000')
            OR
            (id = 69005 AND actor_type = 'USER' AND actor_id <=> 1014
             AND module = 'APPLICATION_WORKSPACE' AND action = 'RECAP_COMPLETE'
             AND target_type <=> 'APPLICATION' AND target_id <=> 41004
             AND occurred_at <=> '2026-07-28 07:05:00.000')
            OR
            (id = 69006 AND actor_type = 'ADMIN' AND actor_id <=> 3001
             AND module = 'ADMIN_ACCOUNT' AND action = 'ADMIN_ACCOUNT_UPDATE'
             AND target_type <=> 'ADMIN_ACCOUNT' AND target_id <=> 3001
             AND occurred_at <=> '2026-07-28 07:06:00.000')
         ));

DROP TEMPORARY TABLE cc_u010_fixture_guard;

DELETE FROM operation_log WHERE id IN (69001,69002,69003,69004,69005,69006);
DELETE FROM application_note
WHERE id IN (43001,43002,43003,43004,43005,43006,43007,43008);
DELETE FROM application_workspace
WHERE application_id IN (41001,41002,41003,41004,41005,41006);

DROP TABLE operation_log;
DROP TABLE application_note;
DROP TABLE application_workspace;

ALTER TABLE job_application
    DROP INDEX idx_application_applicant_submitted;
ALTER TABLE job_position DROP INDEX idx_job_position_created;
ALTER TABLE company DROP INDEX idx_company_created;
ALTER TABLE applicant_resume DROP INDEX idx_applicant_resume_created;
ALTER TABLE applicant_account DROP INDEX idx_applicant_account_created;
