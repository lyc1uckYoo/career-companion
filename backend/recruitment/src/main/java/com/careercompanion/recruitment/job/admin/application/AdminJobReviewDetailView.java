package com.careercompanion.recruitment.job.admin.application;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;
import java.util.List;

public record AdminJobReviewDetailView(
        long jobId,
        long companyId,
        String companyName,
        CompanyReviewStatus companyReviewStatus,
        Long enterpriseAccountId,
        String username,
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
        Instant expiresAt,
        List<String> tags,
        JobLifecycleStatus status,
        long version,
        long contentVersion,
        Long submittedContentVersion,
        Long approvedContentVersion,
        Instant submittedAt,
        Instant publishedAt,
        Instant offlineAt,
        Instant createdAt,
        Instant updatedAt,
        List<AdminJobReviewEventView> events
) {
    public AdminJobReviewDetailView {
        tags = tags == null ? List.of() : List.copyOf(tags);
        events = events == null ? List.of() : List.copyOf(events);
    }
}
