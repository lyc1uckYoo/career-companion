package com.careercompanion.recruitment.ai.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class AiRequests {

    private AiRequests() {
    }

    public record SaveConfig(
            @NotBlank @Size(max = 32) String provider,
            @NotBlank @Size(max = 100) String modelName,
            @NotBlank @Size(max = 500) String baseUrl,
            @Size(max = 500) String apiKey,
            @NotNull Boolean enabled
    ) {
    }

    public record TestConfig(
            @NotBlank @Size(max = 32) String provider,
            @NotBlank @Size(max = 100) String modelName,
            @Size(max = 1000) String message
    ) {
    }
}
