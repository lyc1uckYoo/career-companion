package com.careercompanion.rag.nana.tool;

public record NanaToolResult(
        String toolName,
        String status,
        String summary,
        Object data,
        boolean safeForModel,
        String traceNodeId,
        String errorCode,
        int attempts
) {

    public NanaToolResult {
        attempts = Math.max(1, attempts);
    }

    public static NanaToolResult success(
            String toolName,
            String summary,
            Object data,
            String traceNodeId
    ) {
        return new NanaToolResult(
                toolName,
                "SUCCESS",
                summary,
                data,
                true,
                traceNodeId,
                null,
                1
        );
    }

    public static NanaToolResult error(
            String toolName,
            String summary,
            String traceNodeId,
            String errorCode
    ) {
        return new NanaToolResult(
                toolName,
                "ERROR",
                summary,
                null,
                true,
                traceNodeId,
                errorCode,
                1
        );
    }

    public NanaToolResult withAttempts(int value) {
        return new NanaToolResult(
                toolName,
                status,
                summary,
                data,
                safeForModel,
                traceNodeId,
                errorCode,
                value
        );
    }
}
