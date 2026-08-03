package com.careercompanion.rag.mcp;

public class McpProtocolException extends RuntimeException {

    private final boolean retryable;

    public McpProtocolException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public McpProtocolException(
            String message,
            boolean retryable,
            Throwable cause
    ) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean retryable() {
        return retryable;
    }
}
