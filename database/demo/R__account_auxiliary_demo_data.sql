-- TASK-0036 local-only deterministic Application workspace and operation logs.
-- Run after V001..V010 and R__application_demo_data.sql.

INSERT INTO application_workspace
    (application_id, remark, reminder_at, recap_outcome, recap_completed_at,
     version, created_at, updated_at)
VALUES
    (41001, 'TASK0036-DEMO-WORKSPACE-41001', '2099-01-10 09:00:00.000',
     NULL, NULL, 1, '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (41002, 'TASK0036-DEMO-WORKSPACE-41002', NULL,
     NULL, NULL, 1, '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (41003, 'TASK0036-DEMO-WORKSPACE-41003', '2099-01-20 09:00:00.000',
     NULL, NULL, 1, '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (41004, 'TASK0036-DEMO-WORKSPACE-41004', NULL,
     'ONBOARDED', '2026-07-28 04:00:00.000', 2,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (41005, 'TASK0036-DEMO-WORKSPACE-41005', NULL,
     'COMPANY_REJECTED', '2026-07-28 05:00:00.000', 2,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (41006, 'TASK0036-DEMO-WORKSPACE-41006', NULL,
     'APPLICANT_DECLINED', '2026-07-28 06:00:00.000', 2,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000')
ON DUPLICATE KEY UPDATE
    remark = VALUES(remark),
    reminder_at = VALUES(reminder_at),
    recap_outcome = VALUES(recap_outcome),
    recap_completed_at = VALUES(recap_completed_at),
    version = VALUES(version),
    created_at = VALUES(created_at),
    updated_at = VALUES(updated_at);

INSERT INTO application_note
    (id, application_id, content, version, created_at, updated_at)
VALUES
    (43001, 41001, 'TASK0036-DEMO-NOTE-43001', 0,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (43002, 41001, 'TASK0036-DEMO-NOTE-43002', 0,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (43003, 41002, 'TASK0036-DEMO-NOTE-43003', 0,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (43004, 41003, 'TASK0036-DEMO-NOTE-43004', 0,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (43005, 41003, 'TASK0036-DEMO-NOTE-43005', 0,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (43006, 41004, 'TASK0036-DEMO-NOTE-43006', 0,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (43007, 41005, 'TASK0036-DEMO-NOTE-43007', 0,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000'),
    (43008, 41006, 'TASK0036-DEMO-NOTE-43008', 0,
     '2026-07-28 07:00:00.000', '2026-07-28 07:00:00.000')
ON DUPLICATE KEY UPDATE
    application_id = VALUES(application_id),
    content = VALUES(content),
    version = VALUES(version),
    created_at = VALUES(created_at),
    updated_at = VALUES(updated_at);

INSERT INTO operation_log
    (id, actor_type, actor_id, module, action, target_type, target_id,
     result, error_code, duration_ms, trace_id, occurred_at)
VALUES
    (69001, 'SYSTEM', NULL, 'AUTH', 'APPLICANT_REGISTER',
     'APPLICANT_ACCOUNT', 1011, 'SUCCESS', NULL, 1,
     'task0036-demo-oplog-69001', '2026-07-28 07:01:00.000'),
    (69002, 'SYSTEM', NULL, 'AUTH', 'ENTERPRISE_REGISTER',
     'ENTERPRISE_ACCOUNT', 2001, 'SUCCESS', NULL, 1,
     'task0036-demo-oplog-69002', '2026-07-28 07:02:00.000'),
    (69003, 'USER', 1011, 'APPLICATION_WORKSPACE', 'WORKSPACE_UPDATE',
     'APPLICATION', 41001, 'SUCCESS', NULL, 1,
     'task0036-demo-oplog-69003', '2026-07-28 07:03:00.000'),
    (69004, 'USER', 1011, 'APPLICATION_WORKSPACE', 'NOTE_CREATE',
     'APPLICATION_NOTE', 43001, 'SUCCESS', NULL, 1,
     'task0036-demo-oplog-69004', '2026-07-28 07:04:00.000'),
    (69005, 'USER', 1014, 'APPLICATION_WORKSPACE', 'RECAP_COMPLETE',
     'APPLICATION', 41004, 'SUCCESS', NULL, 1,
     'task0036-demo-oplog-69005', '2026-07-28 07:05:00.000'),
    (69006, 'ADMIN', 3001, 'ADMIN_ACCOUNT', 'ADMIN_ACCOUNT_UPDATE',
     'ADMIN_ACCOUNT', 3001, 'SUCCESS', NULL, 1,
     'task0036-demo-oplog-69006', '2026-07-28 07:06:00.000')
ON DUPLICATE KEY UPDATE
    actor_type = VALUES(actor_type),
    actor_id = VALUES(actor_id),
    module = VALUES(module),
    action = VALUES(action),
    target_type = VALUES(target_type),
    target_id = VALUES(target_id),
    result = VALUES(result),
    error_code = VALUES(error_code),
    duration_ms = VALUES(duration_ms),
    trace_id = VALUES(trace_id),
    occurred_at = VALUES(occurred_at);
