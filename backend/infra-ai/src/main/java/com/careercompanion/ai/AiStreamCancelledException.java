package com.careercompanion.ai;

public final class AiStreamCancelledException extends RuntimeException {

    public AiStreamCancelledException() {
        super("AI stream was cancelled");
    }
}
