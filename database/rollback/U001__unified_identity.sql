-- TASK-0005 / destructive rollback for an explicitly selected development database.
-- Drop dependants first. These are the only objects created by V001.

DROP TABLE IF EXISTS legacy_identity_mapping;
DROP TABLE IF EXISTS admin_account;
DROP TABLE IF EXISTS enterprise_account;
DROP TABLE IF EXISTS applicant_account;
