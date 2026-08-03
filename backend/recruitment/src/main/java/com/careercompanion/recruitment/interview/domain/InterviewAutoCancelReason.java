package com.careercompanion.recruitment.interview.domain;

public enum InterviewAutoCancelReason {
    OFFERED("APPLICATION_OFFERED"),
    REJECTED("APPLICATION_REJECTED"),
    WITHDRAWN("APPLICATION_WITHDRAWN");

    private final String eventReason;

    InterviewAutoCancelReason(String eventReason) {
        this.eventReason = eventReason;
    }

    public String eventReason() {
        return eventReason;
    }
}
