package com.careercompanion.ai;

public record AiToolSelection(
        String toolCallId,
        String toolName,
        String argumentsJson,
        String assistantContent
) {

    public AiToolSelection(
            String toolName,
            String argumentsJson,
            String assistantContent
    ) {
        this(null, toolName, argumentsJson, assistantContent);
    }

    public boolean callsTool() {
        return toolName != null && !toolName.isBlank();
    }
}
