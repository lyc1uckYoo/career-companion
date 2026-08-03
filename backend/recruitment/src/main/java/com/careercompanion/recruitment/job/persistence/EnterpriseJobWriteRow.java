package com.careercompanion.recruitment.job.persistence;

import com.careercompanion.recruitment.job.domain.JobContent;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;
import com.careercompanion.recruitment.job.domain.JobState;

import java.time.Instant;

public record EnterpriseJobWriteRow(
        long jobId,
        long companyId,
        long expectedVersion,
        JobLifecycleStatus expectedStatus,
        JobContent content,
        JobState state,
        Instant submittedAt,
        Instant publishedAt,
        Instant offlineAt,
        Instant expiresAt
) {
}
