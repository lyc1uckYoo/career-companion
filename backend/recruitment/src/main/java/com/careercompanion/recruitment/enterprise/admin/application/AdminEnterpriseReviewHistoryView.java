package com.careercompanion.recruitment.enterprise.admin.application;

import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision;

import java.time.LocalDateTime;

public record AdminEnterpriseReviewHistoryView(
        EnterpriseReviewDecision decision,
        String reason,
        long submittedProfileVersion,
        long reviewerPrincipalId,
        String traceId,
        LocalDateTime reviewedAt
) {
}
