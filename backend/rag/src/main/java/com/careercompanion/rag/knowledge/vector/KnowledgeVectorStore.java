package com.careercompanion.rag.knowledge.vector;

import java.util.List;
import java.util.Map;

public interface KnowledgeVectorStore {

    void ensureCollection();

    void upsert(List<VectorRecord> records);

    void deleteVersion(long documentVersionId);

    void deleteDocument(long documentId);

    List<VectorMatch> search(
            float[] vector,
            List<Long> knowledgeBaseIds,
            int limit
    );

    record VectorRecord(
            String chunkId,
            float[] vector,
            String content,
            Map<String, Object> metadata
    ) {
    }

    record VectorMatch(
            String chunkId,
            double score,
            String content,
            Map<String, Object> metadata
    ) {
    }
}
