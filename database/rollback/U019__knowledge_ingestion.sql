ALTER TABLE knowledge_document
    DROP FOREIGN KEY fk_knowledge_document_current_version;
DROP TABLE IF EXISTS knowledge_ingestion_task;
DROP TABLE IF EXISTS knowledge_document_chunk;
DROP TABLE IF EXISTS knowledge_document_version;
DROP TABLE IF EXISTS knowledge_document;
DROP TABLE IF EXISTS knowledge_base;
