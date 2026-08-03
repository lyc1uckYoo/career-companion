-- TASK-0009 local-only deterministic applicant profile.
-- Run after V001, V002 and R__identity_demo_data.sql.

INSERT INTO applicant_profile
    (applicant_id, gender, school_name, major_name, education_level,
     graduation_year, version)
SELECT
    id, 'UNSPECIFIED', '演示大学', '计算机科学与技术', 'BACHELOR', 2026, 1
FROM applicant_account
WHERE id = 1001
  AND username = 'demo'
ON DUPLICATE KEY UPDATE
    applicant_id = VALUES(applicant_id);
