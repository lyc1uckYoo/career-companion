package com.careercompanion.recruitment.job.admin.application;

import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;

public record AdminJobReviewSummaryView(
        long jobId,
        String title,
        long companyId,
        String companyName,
        long enterpriseAccountId,
        String username,
        EnterpriseAccountStatus accountStatus,
        EmploymentType employmentType,
        String city,
        boolean urgent,
        JobLifecycleStatus status,
        long version,
        long contentVersion,
        Long submittedContentVersion,
        Instant submittedAt,
        Instant publishedAt,
        Instant expiresAt,
        Instant updatedAt
) {
}
