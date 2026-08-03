package com.careercompanion.recruitment.profile.web;

import com.careercompanion.recruitment.profile.application.ApplicantProfileCommand;
import com.careercompanion.recruitment.profile.domain.EducationLevel;
import com.careercompanion.recruitment.profile.domain.Gender;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class ApplicantProfileUpdateRequest {

    @NotBlank
    @Size(max = 64)
    private final String displayName;

    @Size(max = 512)
    @Pattern(
            regexp = "^$|^https?://\\S+$|^/(?!.*\\.\\.)uploads/[A-Za-z0-9._/-]+$"
    )
    private final String avatarUrl;

    @Size(max = 16)
    @Pattern(regexp = "^$|^\\+?[1-9]\\d{5,14}$")
    private final String phone;

    @Size(max = 128)
    @Email
    private final String email;

    private final Gender gender;

    @Size(max = 128)
    private final String schoolName;

    @Size(max = 128)
    private final String majorName;

    private final EducationLevel educationLevel;

    @Min(1900)
    @Max(2100)
    private final Integer graduationYear;

    @NotNull
    @PositiveOrZero
    private final Long version;

    @JsonCreator
    public ApplicantProfileUpdateRequest(
            @JsonProperty(value = "displayName", required = true) String displayName,
            @JsonProperty(value = "avatarUrl", required = true) String avatarUrl,
            @JsonProperty(value = "phone", required = true) String phone,
            @JsonProperty(value = "email", required = true) String email,
            @JsonProperty(value = "gender", required = true) Gender gender,
            @JsonProperty(value = "schoolName", required = true) String schoolName,
            @JsonProperty(value = "majorName", required = true) String majorName,
            @JsonProperty(value = "educationLevel", required = true)
            EducationLevel educationLevel,
            @JsonProperty(value = "graduationYear", required = true) Integer graduationYear,
            @JsonProperty(value = "version", required = true) Long version
    ) {
        this.displayName = displayName;
        this.avatarUrl = avatarUrl;
        this.phone = phone;
        this.email = email;
        this.gender = gender;
        this.schoolName = schoolName;
        this.majorName = majorName;
        this.educationLevel = educationLevel;
        this.graduationYear = graduationYear;
        this.version = version;
    }

    @JsonAnySetter
    public void rejectUnknownField(String fieldName, Object ignored) {
        throw new IllegalArgumentException("Unknown applicant profile field: " + fieldName);
    }

    public ApplicantProfileCommand toCommand() {
        return new ApplicantProfileCommand(
                displayName,
                avatarUrl,
                phone,
                email,
                gender,
                schoolName,
                majorName,
                educationLevel,
                graduationYear,
                version
        );
    }
}
