package com.careercompanion.recruitment.enterprise.web;

import com.careercompanion.recruitment.enterprise.application.EnterpriseProfileCommand;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record EnterpriseProfileUpdateRequest(
        @JsonProperty(value = "name", required = true)
        @NotBlank @Size(max = 100)
        String name,

        @JsonProperty(value = "logoUrl", required = true)
        @Size(max = 512)
        String logoUrl,

        @JsonProperty(value = "industry", required = true)
        @Size(max = 100)
        String industry,

        @JsonProperty(value = "city", required = true)
        @Size(max = 50)
        String city,

        @JsonProperty(value = "address", required = true)
        @Size(max = 255)
        String address,

        @JsonProperty(value = "websiteUrl", required = true)
        @Size(max = 512)
        String websiteUrl,

        @JsonProperty(value = "recruitmentUrl", required = true)
        @Size(max = 512)
        String recruitmentUrl,

        @JsonProperty(value = "scaleCode", required = true)
        @Min(1) @Max(5)
        Integer scaleCode,

        @JsonProperty(value = "description", required = true)
        @Size(max = 2000)
        String description,

        @JsonProperty(value = "version", required = true)
        @NotNull @PositiveOrZero
        Long version
) {

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException("Unknown enterprise profile field: " + fieldName);
    }

    public EnterpriseProfileCommand toCommand() {
        return new EnterpriseProfileCommand(
                name,
                logoUrl,
                industry,
                city,
                address,
                websiteUrl,
                recruitmentUrl,
                scaleCode,
                description,
                version
        );
    }
}
