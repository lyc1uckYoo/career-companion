package com.careercompanion.recruitment.job.application;

import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobContent;

import java.time.Instant;
import java.util.List;

public record EnterpriseJobContentCommand(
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
    public JobContent toContent() {
        return JobContent.create(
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
}
