package com.careercompanion.recruitment.resume.web;

import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ResumeStatusUpdateRequest(
        @JsonProperty(value = "status", required = true)
        @NotNull
        ResumeStatus status,

        @JsonProperty(value = "version", required = true)
        @NotNull @PositiveOrZero
        Long version
) {

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException("Unknown resume status field: " + fieldName);
    }
}
