package com.careercompanion.recruitment.enterprise.domain;

public final class EnterpriseReviewRuleException extends IllegalStateException {

    private final EnterpriseReviewViolation violation;

    public EnterpriseReviewRuleException(EnterpriseReviewViolation violation) {
        super(violation.name());
        this.violation = violation;
    }

    public EnterpriseReviewViolation violation() {
        return violation;
    }
}
