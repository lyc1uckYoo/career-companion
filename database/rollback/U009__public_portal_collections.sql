-- Fail closed before any DROP when relationship facts exist. The guard is
-- session-scoped, so a rejected rollback leaves no persistent helper object.
CREATE TEMPORARY TABLE cc_u009_relationship_guard (
    relation_count BIGINT NOT NULL,
    CONSTRAINT chk_u009_relationships_empty CHECK (relation_count = 0)
);
INSERT INTO cc_u009_relationship_guard (relation_count)
SELECT
    (SELECT COUNT(*) FROM applicant_company_follow)
    + (SELECT COUNT(*) FROM applicant_job_collection);
DROP TEMPORARY TABLE cc_u009_relationship_guard;

DROP TABLE applicant_job_collection;
DROP TABLE applicant_company_follow;
DROP TABLE success_testimonial;
DROP TABLE school_blessing;
DROP TABLE public_major;
DROP TABLE public_school;
