package com.careercompanion.rag.knowledge.search;

import java.util.List;

public record KnowledgeQueryPlan(
        String originalQuery,
        String standaloneQuery,
        List<String> subQuestions,
        List<String> keywords,
        boolean contextResolved,
        String summary
) {
    public KnowledgeQueryPlan {
        subQuestions = List.copyOf(subQuestions);
        keywords = List.copyOf(keywords);
    }
}
