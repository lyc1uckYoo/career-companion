package com.careercompanion.recruitment.resume.web;

import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ResumeReplaceRequest(
        @JsonProperty(value = "title", required = true)
        @NotBlank @Size(max = 100)
        String title,

        @JsonProperty(value = "description", required = true)
        @Size(max = 500)
        String description,

        @JsonProperty(value = "templateCode", required = true)
        @NotNull
        ResumeTemplateCode templateCode,

        @JsonProperty(value = "name", required = true)
        @NotBlank @Size(max = 64)
        String name,

        @JsonProperty(value = "phone", required = true)
        @NotBlank @Size(max = 32)
        @Pattern(regexp = "^\\+?[1-9]\\d{5,14}$")
        String phone,

        @JsonProperty(value = "email", required = true)
        @NotBlank @Size(max = 128) @Email
        String email,

        @JsonProperty(value = "targetPosition", required = true)
        @Size(max = 128)
        String targetPosition,

        @JsonProperty(value = "avatarUrl", required = true)
        @Size(max = 512)
        @Pattern(regexp = "^$|^https?://\\S+$|^/(?!.*\\.\\.)uploads/[A-Za-z0-9._/-]+$")
        String avatarUrl,

        @JsonProperty(value = "education", required = true)
        @NotNull @Size(max = 10) List<@NotNull @Valid ResumeEducationRequest> education,

        @JsonProperty(value = "experience", required = true)
        @NotNull @Size(max = 20) List<@NotNull @Valid ResumeExperienceRequest> experience,

        @JsonProperty(value = "skills", required = true)
        @NotNull @Size(max = 30) List<@NotNull @Valid ResumeSkillRequest> skills,

        @JsonProperty(value = "version", required = true)
        @NotNull @PositiveOrZero
        Long version
) implements ResumeContentPayload {

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException("Unknown resume field: " + fieldName);
    }
}
