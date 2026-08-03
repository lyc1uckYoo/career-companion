package com.careercompanion.recruitment.job.web;

import com.careercompanion.recruitment.job.application.EnterpriseJobContentCommand;
import com.careercompanion.recruitment.job.application.EnterpriseJobException;
import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.fasterxml.jackson.annotation.JsonAnySetter;

import java.time.Instant;
import java.util.List;

public record EnterpriseJobUpdateRequest(
        Long version,
        String title,
        EmploymentType employmentType,
        String city,
        String address,
        Integer salaryMin,
        Integer salaryMax,
        String salaryDescription,
        ExperienceLevel experienceLevel,
        EducationLevel educationLevel,
        String majorRequirement,
        String description,
        String requirements,
        String responsibilities,
        boolean urgent,
        Instant expiresAt,
        List<String> tags
) {
    public long requireVersion() {
        if (version == null || version < 0) {
            throw EnterpriseJobException.validationFailed();
        }
        return version;
    }

    public EnterpriseJobContentCommand toCommand() {
        return new EnterpriseJobContentCommand(
                title,
                employmentType,
                city,
                address,
                salaryMin,
                salaryMax,
                salaryDescription,
                experienceLevel,
                educationLevel,
                majorRequirement,
                description,
                requirements,
                responsibilities,
                urgent,
                expiresAt,
                tags
        );
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw EnterpriseJobException.validationFailed();
    }
}
