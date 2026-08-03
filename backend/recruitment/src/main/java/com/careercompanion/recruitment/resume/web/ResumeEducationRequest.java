package com.careercompanion.recruitment.resume.web;

import com.careercompanion.recruitment.resume.application.ResumeEducationCommand;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResumeEducationRequest(
        @JsonProperty(value = "schoolName", required = true)
        @NotBlank @Size(max = 128)
        String schoolName,

        @JsonProperty(value = "majorName", required = true)
        @NotBlank @Size(max = 128)
        String majorName,

        @JsonProperty(value = "degree", required = true)
        @Size(max = 64)
        String degree,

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
        @Size(max = 2000)
        String description
) {

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException("Unknown education field: " + fieldName);
    }

    ResumeEducationCommand toCommand() {
        return new ResumeEducationCommand(
                schoolName,
                majorName,
                degree,
                startMonth,
                endMonth,
                current,
                description
        );
    }
}
