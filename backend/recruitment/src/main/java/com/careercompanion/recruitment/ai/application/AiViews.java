package com.careercompanion.recruitment.ai.application;

import java.time.LocalDateTime;
import java.util.List;

public final class AiViews {

    private AiViews() {
    }

    public record ModelConfig(
            long id,
            String provider,
            String modelName,
            String baseUrl,
            boolean apiKeyConfigured,
            boolean enabled,
            boolean current,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record Configuration(
            String currentProvider,
            List<ModelConfig> models
    ) {
    }

    public record TestResult(
            String result,
            long responseTimeMs
    ) {
    }

    public record Diagnosis(
            String markdown
    ) {
    }
}
