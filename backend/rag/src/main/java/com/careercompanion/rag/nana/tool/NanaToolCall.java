package com.careercompanion.rag.nana.tool;

public record NanaToolCall(
        String toolCallId,
        String toolName,
        String argumentsJson,
        String traceNodeId,
        String conversationId,
        DecisionSource decisionSource
) {

    public NanaToolCall {
        decisionSource = decisionSource == null
                ? DecisionSource.MODEL
                : decisionSource;
    }

    public NanaToolCall(
            String toolCallId,
            String toolName,
            String argumentsJson,
            String traceNodeId,
            String conversationId
    ) {
        this(
                toolCallId,
                toolName,
                argumentsJson,
                traceNodeId,
                conversationId,
                DecisionSource.MODEL
        );
    }

    public NanaToolCall(
            String toolCallId,
            String toolName,
            String argumentsJson,
            String traceNodeId
    ) {
        this(
                toolCallId,
                toolName,
                argumentsJson,
                traceNodeId,
                null,
                DecisionSource.MODEL
        );
    }

    public NanaToolCall(
            String toolName,
            String argumentsJson,
            String traceNodeId
    ) {
        this(
                null,
                toolName,
                argumentsJson,
                traceNodeId,
                null,
                DecisionSource.MODEL
        );
    }

    public NanaToolCall withConversationId(String value) {
        return new NanaToolCall(
                toolCallId,
                toolName,
                argumentsJson,
                traceNodeId,
                value,
                decisionSource
        );
    }

    public NanaToolCall withDecisionSource(DecisionSource value) {
        return new NanaToolCall(
                toolCallId,
                toolName,
                argumentsJson,
                traceNodeId,
                conversationId,
                value
        );
    }

    public enum DecisionSource {
        MODEL,
        POLICY_REQUIRED
    }
}
