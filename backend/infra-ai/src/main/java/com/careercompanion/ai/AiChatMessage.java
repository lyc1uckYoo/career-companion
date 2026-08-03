package com.careercompanion.ai;

public record AiChatMessage(
        String role,
        String content,
        String toolCallId,
        String toolName,
        String toolArgumentsJson
) {

    public AiChatMessage(String role, String content) {
        this(role, content, null, null, null);
    }

    public static AiChatMessage assistantToolCall(
            String toolCallId,
            String toolName,
            String argumentsJson,
            String content
    ) {
        return new AiChatMessage(
                "assistant",
                content,
                toolCallId,
                toolName,
                argumentsJson
        );
    }

    public static AiChatMessage toolResult(
            String toolCallId,
            String toolName,
            String content
    ) {
        return new AiChatMessage(
                "tool",
                content,
                toolCallId,
                toolName,
                null
        );
    }

    public boolean hasToolCall() {
        return "assistant".equals(role)
                && toolCallId != null
                && !toolCallId.isBlank()
                && toolName != null
                && !toolName.isBlank();
    }
}
