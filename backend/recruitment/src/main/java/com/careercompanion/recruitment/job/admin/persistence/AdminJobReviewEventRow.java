package com.careercompanion.recruitment.job.admin.persistence;

import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.job.domain.JobEventType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;

public record AdminJobReviewEventRow(
        long eventId,
        JobEventType eventType,
        JobLifecycleStatus beforeStatus,
        JobLifecycleStatus afterStatus,
        Long jobVersionBefore,
        long jobVersionAfter,
        long contentVersion,
        String reason,
        PrincipalType operatorPrincipalType,
        long operatorPrincipalId,
        String traceId,
        Instant occurredAt
) {
}
