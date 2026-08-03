-- TASK-0010 rollback.
-- Drops children before the aggregate root; identity and applicant profile remain intact.

DROP TABLE IF EXISTS resume_skill;
DROP TABLE IF EXISTS resume_experience;
DROP TABLE IF EXISTS resume_education;
DROP TABLE IF EXISTS applicant_resume;
