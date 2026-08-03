package com.careercompanion.recruitment.application.domain;

public final class ApplicationRuleException extends IllegalStateException {

    private final ApplicationViolation violation;

    public ApplicationRuleException(ApplicationViolation violation) {
        super(violation.name());
        this.violation = violation;
    }

    public ApplicationViolation violation() {
        return violation;
    }
}
