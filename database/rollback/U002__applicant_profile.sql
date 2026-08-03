-- TASK-0009 rollback.
-- Removes only the profile extension; V001 identity tables and accounts remain intact.

DROP TABLE IF EXISTS applicant_profile;
