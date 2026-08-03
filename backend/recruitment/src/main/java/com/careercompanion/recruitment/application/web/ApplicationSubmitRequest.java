package com.careercompanion.recruitment.application.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ApplicationSubmitRequest(
        @JsonProperty(value = "jobId", required = true)
        @NotNull @Positive Long jobId,

        @JsonProperty(value = "resumeId", required = true)
        @NotNull @Positive Long resumeId
) {
    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException(
                "Unknown application submission field: " + fieldName
        );
    }
}
