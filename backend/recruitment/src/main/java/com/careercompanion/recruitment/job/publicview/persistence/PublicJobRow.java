package com.careercompanion.recruitment.job.publicview.persistence;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;

public record PublicJobRow(
        long jobId,
        long companyId,
        String companyName,
        String companyLogoUrl,
        CompanyReviewStatus companyReviewStatus,
        EnterpriseAccountStatus accountStatus,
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
        Instant expiresAt
) {
}
