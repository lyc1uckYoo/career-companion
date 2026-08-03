package com.careercompanion.recruitment.notification.domain;

public final class AnnouncementRuleException extends IllegalStateException {

    private final AnnouncementViolation violation;

    public AnnouncementRuleException(AnnouncementViolation violation) {
        super(violation.name());
        this.violation = violation;
    }

    public AnnouncementViolation violation() {
        return violation;
    }
}
