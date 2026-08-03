package com.careercompanion.recruitment.enterprise.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record EnterpriseReviewSubmissionRequest(
        @JsonProperty(value = "version", required = true)
        @NotNull @PositiveOrZero
        Long version
) {

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException(
                "Unknown enterprise review submission field: " + fieldName
        );
    }
}
