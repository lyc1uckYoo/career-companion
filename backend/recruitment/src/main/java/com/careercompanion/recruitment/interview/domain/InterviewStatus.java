package com.careercompanion.recruitment.interview.domain;

public enum InterviewStatus {
    SCHEDULED,
    COMPLETED,
    CANCELLED,
    NO_SHOW;

    public boolean terminal() {
        return this != SCHEDULED;
    }
}
