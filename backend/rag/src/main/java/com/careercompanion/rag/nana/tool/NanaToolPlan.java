package com.careercompanion.rag.nana.tool;

public record NanaToolPlan(
        Decision decision,
        String analysisSummary,
        String clarificationQuestion,
        NanaToolCall toolCall
) {

    public NanaToolPlan {
        decision = decision == null ? Decision.CHAT : decision;
        analysisSummary = normalize(analysisSummary);
        clarificationQuestion = normalize(clarificationQuestion);
    }

    public static NanaToolPlan chat() {
        return new NanaToolPlan(
                Decision.CHAT,
                null,
                null,
                null
        );
    }

    public boolean callsTool() {
        return decision == Decision.TOOL && toolCall != null;
    }

    public boolean requiresClarification() {
        return decision == Decision.CLARIFY;
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public enum Decision {
        CHAT,
        CLARIFY,
        TOOL
    }
}
