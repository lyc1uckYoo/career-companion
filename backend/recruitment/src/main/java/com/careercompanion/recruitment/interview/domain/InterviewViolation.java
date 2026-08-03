package com.careercompanion.recruitment.interview.domain;

public enum InterviewViolation {
    STATE_SNAPSHOT_INVALID,
    DETAILS_INVALID,
    STATE_CONFLICT,
    VERSION_CONFLICT,
    ACTOR_NOT_ALLOWED,
    TIME_CONFLICT,
    CANCELLATION_REASON_REQUIRED,
    DECLINE_REASON_INVALID,
    AUTO_CANCEL_REASON_INVALID
}
