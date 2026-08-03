package com.careercompanion.recruitment.resume.web;

import com.careercompanion.recruitment.resume.application.ResumeExperienceCommand;
import com.careercompanion.recruitment.resume.domain.EmploymentType;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResumeExperienceRequest(
        @JsonProperty(value = "companyName", required = true)
        @NotBlank @Size(max = 128)
        String companyName,

        @JsonProperty(value = "position", required = true)
        @NotBlank @Size(max = 128)
        String position,

        @JsonProperty(value = "employmentType", required = true)
        @NotNull
        EmploymentType employmentType,

        @JsonProperty(value = "startMonth", required = true)
        @NotBlank @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$")
        String startMonth,

        @JsonProperty(value = "endMonth", required = true)
        @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$")
        String endMonth,

        @JsonProperty(value = "current", required = true)
        @NotNull
        Boolean current,

        @JsonProperty(value = "description", required = true)
        @Size(max = 4000)
        String description
) {

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException("Unknown experience field: " + fieldName);
    }

    ResumeExperienceCommand toCommand() {
        return new ResumeExperienceCommand(
                companyName,
                position,
                employmentType,
                startMonth,
                endMonth,
                current,
                description
        );
    }
}
