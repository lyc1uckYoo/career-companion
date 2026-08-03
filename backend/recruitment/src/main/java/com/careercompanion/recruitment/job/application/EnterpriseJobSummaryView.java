package com.careercompanion.recruitment.job.application;

import com.careercompanion.recruitment.job.domain.EffectiveVisibility;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;

public record EnterpriseJobSummaryView(
        long jobId,
        String title,
        EmploymentType employmentType,
        String city,
        Integer salaryMin,
        Integer salaryMax,
        String salaryDescription,
        boolean urgent,
        JobLifecycleStatus status,
        long version,
        long contentVersion,
        Instant submittedAt,
        Instant publishedAt,
        Instant expiresAt,
        EffectiveVisibility effectiveVisibility,
        String latestRejectionReason,
        Instant updatedAt
) {
}
