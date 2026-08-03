package com.careercompanion.rag.nana.tool;

public class NanaToolRetryableException extends RuntimeException {

    public NanaToolRetryableException(
            String message,
            Throwable cause
    ) {
        super(message, cause);
    }

    public NanaToolRetryableException(String message) {
        super(message);
    }
}
