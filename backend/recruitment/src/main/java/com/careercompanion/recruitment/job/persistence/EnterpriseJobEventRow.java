package com.careercompanion.recruitment.job.persistence;

import com.careercompanion.recruitment.job.domain.JobEventType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.time.Instant;

public record EnterpriseJobEventRow(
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
