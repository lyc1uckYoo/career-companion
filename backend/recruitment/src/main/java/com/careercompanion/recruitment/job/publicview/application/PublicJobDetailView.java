package com.careercompanion.recruitment.job.publicview.application;

import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;

import java.time.Instant;
import java.util.List;

public record PublicJobDetailView(
        long jobId,
        long companyId,
        String companyName,
        String companyLogoUrl,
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
        List<String> tags,
        String description,
        String requirements,
        String responsibilities,
        boolean urgent,
        Instant publishedAt,
        Instant expiresAt
) {
    public PublicJobDetailView {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
