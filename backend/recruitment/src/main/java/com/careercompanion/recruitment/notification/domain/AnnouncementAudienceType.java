package com.careercompanion.recruitment.notification.domain;

public enum AnnouncementAudienceType {
    USER_ALL(false),
    ENTERPRISE_ALL(false),
    ALL(false),
    USER_ONE(true),
    ENTERPRISE_ONE(true);

    private final boolean targeted;

    AnnouncementAudienceType(boolean targeted) {
        this.targeted = targeted;
    }

    public boolean targeted() {
        return targeted;
    }
}
