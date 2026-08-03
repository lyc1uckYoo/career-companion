-- TASK-0013 local development rollback.
-- Export enterprise_review_record and company first when their facts must be
-- retained. Numeric company_id values are deliberately preserved after the
-- foreign key is removed so a later V004 re-application can recover ownership.

DROP TRIGGER IF EXISTS trg_enterprise_review_record_no_update;
DROP TRIGGER IF EXISTS trg_enterprise_review_record_no_delete;
DROP TABLE IF EXISTS enterprise_review_record;

ALTER TABLE enterprise_account
    DROP FOREIGN KEY fk_enterprise_company,
    DROP INDEX uk_enterprise_company,
    MODIFY COLUMN company_id BIGINT NULL COMMENT '公司表建立后补充外键';

-- Remove only the two accounts introduced by the TASK-0013 local demo.
DELETE FROM enterprise_account
WHERE (id = 2002 AND username = 'enterprise-active')
   OR (id = 2003 AND username = 'enterprise-rejected');

DROP TABLE IF EXISTS company;
