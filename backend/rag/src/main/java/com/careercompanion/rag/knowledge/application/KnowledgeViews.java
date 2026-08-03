package com.careercompanion.rag.knowledge.application;

import java.time.Instant;
import java.util.List;

public final class KnowledgeViews {

    private KnowledgeViews() {
    }

    public record Base(
            long id,
            String name,
            String description,
            String collectionName,
            KnowledgeBaseVisibility visibility,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record Document(
            long id,
            long knowledgeBaseId,
            String name,
            String sourceUrl,
            Long currentVersionId,
            String status,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record Task(
            String id,
            long knowledgeBaseId,
            long documentId,
            long documentVersionId,
            String operationType,
            String status,
            String errorCode,
            String errorMessage,
            Instant startedAt,
            Instant completedAt
    ) {
    }

    public record BaseDetail(Base knowledgeBase, List<Document> documents) {
    }

    public record AclEntry(String subjectType, long subjectId) {
    }
}
