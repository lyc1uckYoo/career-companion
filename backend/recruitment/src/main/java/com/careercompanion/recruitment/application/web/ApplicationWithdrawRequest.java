package com.careercompanion.recruitment.application.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ApplicationWithdrawRequest(
        @JsonProperty(value = "version", required = true)
        @NotNull @PositiveOrZero Long version,

        @JsonProperty("reason")
        @Size(max = 500) String reason
) {
    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException(
                "Unknown application withdrawal field: " + fieldName
        );
    }
}
