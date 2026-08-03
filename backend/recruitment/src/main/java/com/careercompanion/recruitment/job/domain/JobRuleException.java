package com.careercompanion.recruitment.job.domain;

public final class JobRuleException extends IllegalStateException {

    private final JobViolation violation;

    public JobRuleException(JobViolation violation) {
        super(violation.name());
        this.violation = violation;
    }

    public JobViolation violation() {
        return violation;
    }
}
