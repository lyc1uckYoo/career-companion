package com.careercompanion.recruitment.enterprise.admin.application;

import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision;

public record AdminEnterpriseReviewDecisionCommand(
        EnterpriseReviewDecision decision,
        String reason,
        long profileVersion
) {

    public static AdminEnterpriseReviewDecisionCommand parse(
            String decision,
            String reason,
            Long profileVersion
    ) {
        EnterpriseReviewDecision parsedDecision;
        try {
            parsedDecision = EnterpriseReviewDecision.valueOf(decision);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw AdminEnterpriseReviewException.decisionInvalid();
        }
        if (profileVersion == null || profileVersion < 0) {
            throw AdminEnterpriseReviewException.validationFailed();
        }
        String normalizedReason = normalize(reason);
        validateReason(parsedDecision, normalizedReason);
        return new AdminEnterpriseReviewDecisionCommand(
                parsedDecision,
                normalizedReason,
                profileVersion
        );
    }

    private static void validateReason(
            EnterpriseReviewDecision decision,
            String reason
    ) {
        if (decision == EnterpriseReviewDecision.REJECT
                && (reason == null || reason.length() < 2 || reason.length() > 500)) {
            throw AdminEnterpriseReviewException.reasonRequired();
        }
        if (decision == EnterpriseReviewDecision.APPROVE
                && reason != null
                && reason.length() > 500) {
            throw AdminEnterpriseReviewException.reasonRequired();
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
