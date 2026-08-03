package com.careercompanion.ai;

public record AiCallConfig(
        String provider,
        String modelName,
        String baseUrl,
        String apiKey
) {
}
