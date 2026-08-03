package com.careercompanion.recruitment.enterprise.admin.persistence;

import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision;

import java.time.LocalDateTime;

public record AdminEnterpriseReviewHistoryRow(
        long id,
        EnterpriseReviewDecision decision,
        String reason,
        long submittedProfileVersion,
        long reviewerPrincipalId,
        String traceId,
        LocalDateTime reviewedAt
) {
}
