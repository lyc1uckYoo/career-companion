package com.careercompanion.recruitment.interview.domain;

public final class InterviewRuleException extends IllegalStateException {

    private final InterviewViolation violation;

    public InterviewRuleException(InterviewViolation violation) {
        super(violation.name());
        this.violation = violation;
    }

    public InterviewViolation violation() {
        return violation;
    }
}
