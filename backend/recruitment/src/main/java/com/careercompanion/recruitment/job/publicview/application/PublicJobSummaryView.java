package com.careercompanion.recruitment.job.publicview.application;

import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;

import java.time.Instant;
import java.util.List;

public record PublicJobSummaryView(
        long jobId,
        long companyId,
        String companyName,
        String companyLogoUrl,
        String title,
        EmploymentType employmentType,
        String city,
        Integer salaryMin,
        Integer salaryMax,
        String salaryDescription,
        ExperienceLevel experienceLevel,
        EducationLevel educationLevel,
        List<String> tags,
        String descriptionExcerpt,
        boolean urgent,
        Instant publishedAt,
        Instant expiresAt
) {
    public PublicJobSummaryView {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
