package com.careercompanion.recruitment.job.persistence;

import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;

public record EnterpriseJobRow(
        long jobId,
        long companyId,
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
        JobLifecycleStatus lifecycleStatus,
        long version,
        long contentVersion,
        Long submittedContentVersion,
        Long approvedContentVersion,
        Instant submittedAt,
        Instant publishedAt,
        Instant offlineAt,
        Instant expiresAt,
        String latestRejectionReason,
        Instant latestRejectionAt,
        Instant createdAt,
        Instant updatedAt
) {
}
