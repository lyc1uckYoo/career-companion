package com.careercompanion.recruitment.resume.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResumeSkillRequest(
        @JsonProperty(value = "name", required = true)
        @NotBlank @Size(max = 64)
        String name
) {

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException("Unknown skill field: " + fieldName);
    }
}
