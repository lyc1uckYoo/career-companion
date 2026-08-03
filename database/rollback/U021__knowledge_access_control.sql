DROP TABLE IF EXISTS knowledge_base_acl;

ALTER TABLE knowledge_base
    DROP CHECK chk_knowledge_base_visibility,
    DROP COLUMN visibility;
