package com.careercompanion.recruitment.application.enterprise.web;

import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record EnterpriseApplicationTransitionRequest(
        @JsonProperty(value = "targetStatus", required = true)
        @NotNull
        ApplicationStatus targetStatus,
        @JsonProperty(value = "version", required = true)
        @NotNull
        @PositiveOrZero
        Long version,
        @JsonProperty("reason")
        String reason
) {
}
