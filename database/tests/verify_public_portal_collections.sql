-- Every assertion inserts 0 into a checked temporary table. Any false
-- assertion inserts 1, makes mysql exit non-zero, and leaves no helper object.
CREATE TEMPORARY TABLE cc_sp01_assertion (
    failed BOOLEAN NOT NULL,
    CONSTRAINT chk_cc_sp01_assertion CHECK (failed = FALSE)
);

INSERT INTO cc_sp01_assertion
SELECT COUNT(*) <> 6
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('public_school','public_major','school_blessing',
                     'success_testimonial','applicant_company_follow',
                     'applicant_job_collection');

INSERT INTO cc_sp01_assertion
SELECT COUNT(DISTINCT CONCAT(table_name, ':', index_name)) <> 2
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND index_name IN ('uk_applicant_company_follow','uk_applicant_job_collection')
  AND non_unique = 0;

INSERT INTO cc_sp01_assertion
SELECT COUNT(*) <> 4
FROM information_schema.referential_constraints
WHERE constraint_schema = DATABASE()
  AND table_name IN ('applicant_company_follow','applicant_job_collection')
  AND update_rule = 'RESTRICT'
  AND delete_rule = 'RESTRICT';

INSERT INTO cc_sp01_assertion SELECT COUNT(*) = 0 FROM public_school;
INSERT INTO cc_sp01_assertion SELECT COUNT(*) = 0 FROM public_major;
INSERT INTO cc_sp01_assertion SELECT COUNT(*) = 0 FROM school_blessing;
INSERT INTO cc_sp01_assertion SELECT COUNT(*) = 0 FROM success_testimonial;

DROP TEMPORARY TABLE cc_sp01_assertion;
