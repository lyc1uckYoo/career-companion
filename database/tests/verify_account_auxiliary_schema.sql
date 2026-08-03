-- TASK-0036 verification. The caller selects the target schema explicitly.
-- This script mutates only a temporary assertion table.

CREATE TEMPORARY TABLE cc_task0036_assertion (
    failures BIGINT NOT NULL,
    CONSTRAINT chk_task0036_assertion CHECK (failures = 0)
);

INSERT INTO cc_task0036_assertion (failures)
SELECT
    (SELECT ABS(COUNT(*) - 3)
     FROM information_schema.tables
     WHERE table_schema = DATABASE()
       AND table_name IN (
           'application_workspace',
           'application_note',
           'operation_log'
       ))
  + (SELECT ABS(COUNT(*) - 6)
     FROM application_workspace
     WHERE application_id BETWEEN 41001 AND 41006)
  + (SELECT ABS(COUNT(*) - 8)
     FROM application_note
     WHERE id BETWEEN 43001 AND 43008)
  + (SELECT ABS(COUNT(*) - 6)
     FROM operation_log
     WHERE id BETWEEN 69001 AND 69006)
  + (SELECT COUNT(*)
     FROM application_workspace
     WHERE application_id BETWEEN 41001 AND 41006
       AND (
           remark <> CONCAT('TASK0036-DEMO-WORKSPACE-', application_id)
           OR created_at <> '2026-07-28 07:00:00.000'
           OR updated_at <> '2026-07-28 07:00:00.000'
       ))
  + (SELECT COUNT(*)
     FROM application_note
     WHERE id BETWEEN 43001 AND 43008
       AND (
           content <> CONCAT('TASK0036-DEMO-NOTE-', id)
           OR version <> 0
           OR created_at <> '2026-07-28 07:00:00.000'
           OR updated_at <> '2026-07-28 07:00:00.000'
       ))
  + (SELECT COUNT(*)
     FROM operation_log
     WHERE id BETWEEN 69001 AND 69006
       AND (
           trace_id <> CONCAT('task0036-demo-oplog-', id)
           OR result <> 'SUCCESS'
           OR error_code IS NOT NULL
           OR duration_ms <> 1
       ))
  + (SELECT ABS(COUNT(DISTINCT index_name) - 8)
     FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND index_name IN (
           'idx_workspace_reminder',
           'idx_workspace_recap',
           'idx_application_note_page',
           'idx_operation_log_time',
           'idx_operation_log_actor',
           'idx_operation_log_filter',
           'idx_operation_log_trace',
           'idx_application_applicant_submitted'
       ))
  + (SELECT ABS(COUNT(DISTINCT index_name) - 4)
     FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND index_name IN (
           'idx_applicant_account_created',
           'idx_applicant_resume_created',
           'idx_company_created',
           'idx_job_position_created'
       ));

DROP TEMPORARY TABLE cc_task0036_assertion;

SELECT 'TASK0036_DATABASE_SCHEMA=PASS';
