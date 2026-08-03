package com.careercompanion.recruitment.job.admin.application;

import java.util.Locale;

public record AdminJobReviewDecisionCommand(
        AdminJobReviewDecision decision,
        String reason,
        long version,
        long submittedContentVersion
) {
    public static AdminJobReviewDecisionCommand parse(
            String decisionValue,
            String reasonValue,
            Long version,
            Long submittedContentVersion
    ) {
        AdminJobReviewDecision decision = parseDecision(decisionValue);
        if (version == null
                || submittedContentVersion == null
                || version < 0
                || submittedContentVersion < 0) {
            throw AdminJobReviewException.validationFailed();
        }
        return new AdminJobReviewDecisionCommand(
                decision,
                normalizeReason(decision, reasonValue),
                version,
                submittedContentVersion
        );
    }

    private static AdminJobReviewDecision parseDecision(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw AdminJobReviewException.decisionInvalid();
        }
        try {
            return AdminJobReviewDecision.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw AdminJobReviewException.decisionInvalid();
        }
    }

    private static String normalizeReason(
            AdminJobReviewDecision decision,
            String value
    ) {
        String normalized = value == null ? null : value.trim();
        if (normalized != null && normalized.isEmpty()) {
            normalized = null;
        }
        if (decision == AdminJobReviewDecision.REJECT
                && (normalized == null || normalized.length() < 2)) {
            throw AdminJobReviewException.reasonRequired();
        }
        if (normalized != null && normalized.length() > 500) {
            if (decision == AdminJobReviewDecision.REJECT) {
                throw AdminJobReviewException.reasonRequired();
            }
            throw AdminJobReviewException.validationFailed();
        }
        return normalized;
    }
}
