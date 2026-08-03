package com.careercompanion.ai;

public record AiStreamOptions(
        AiThinkingMode thinkingMode,
        int maxOutputTokens
) {

    public AiStreamOptions {
        if (thinkingMode == null) {
            throw new IllegalArgumentException("thinkingMode");
        }
        if (maxOutputTokens < 128) {
            throw new IllegalArgumentException("maxOutputTokens");
        }
    }

    public static AiStreamOptions disabled(int maxOutputTokens) {
        return new AiStreamOptions(
                AiThinkingMode.DISABLED,
                maxOutputTokens
        );
    }

    public static AiStreamOptions enabled(int maxOutputTokens) {
        return new AiStreamOptions(
                AiThinkingMode.ENABLED,
                maxOutputTokens
        );
    }
}
