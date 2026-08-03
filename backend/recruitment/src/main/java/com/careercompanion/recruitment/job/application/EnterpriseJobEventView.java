package com.careercompanion.recruitment.job.application;

import com.careercompanion.recruitment.job.domain.JobEventType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;

public record EnterpriseJobEventView(
        long eventId,
        JobEventType eventType,
        JobLifecycleStatus beforeStatus,
        JobLifecycleStatus afterStatus,
        Long jobVersionBefore,
        long jobVersionAfter,
        long contentVersion,
        String reason,
        Instant occurredAt
) {
}
