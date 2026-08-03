package com.careercompanion.recruitment.application.domain;

public enum ApplicationStatus {
    SUBMITTED,
    SCREENING,
    INTERVIEW,
    OFFER,
    REJECTED,
    WITHDRAWN;

    public boolean terminal() {
        return this == REJECTED || this == WITHDRAWN;
    }
}
