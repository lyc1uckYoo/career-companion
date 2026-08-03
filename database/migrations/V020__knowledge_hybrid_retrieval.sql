-- TASK-0044 / MySQL 8.0
-- Chinese-aware full-text index used by the keyword retrieval channel.

ALTER TABLE knowledge_document_chunk
    ADD FULLTEXT KEY ft_knowledge_chunk_content (content) WITH PARSER ngram;
