package com.careercompanion.recruitment.notification.domain;

public enum AnnouncementViolation {
    CONTENT_INVALID,
    AUDIENCE_INVALID,
    STATE_SNAPSHOT_INVALID,
    STATE_CONFLICT,
    VERSION_CONFLICT,
    ACTOR_NOT_ALLOWED,
    OCCURRED_AT_INVALID,
    WITHDRAW_REASON_REQUIRED
}
