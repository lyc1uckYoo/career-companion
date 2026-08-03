package com.careercompanion.recruitment.job.application;

import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EffectiveVisibility;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;
import java.util.List;

public record EnterpriseJobDetailView(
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
        EffectiveVisibility effectiveVisibility,
        String latestRejectionReason,
        Instant latestRejectionAt,
        Instant createdAt,
        Instant updatedAt,
        List<EnterpriseJobEventView> events
) {
    public EnterpriseJobDetailView {
        tags = List.copyOf(tags);
        events = List.copyOf(events);
    }
}
