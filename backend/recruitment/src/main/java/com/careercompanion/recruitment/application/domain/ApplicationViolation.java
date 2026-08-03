package com.careercompanion.recruitment.application.domain;

public enum ApplicationViolation {
    STATE_SNAPSHOT_INVALID,
    STATE_CONFLICT,
    VERSION_CONFLICT,
    ACTOR_NOT_ALLOWED,
    REJECTION_REASON_REQUIRED,
    WITHDRAW_REASON_INVALID,
    OCCURRED_AT_INVALID
}
