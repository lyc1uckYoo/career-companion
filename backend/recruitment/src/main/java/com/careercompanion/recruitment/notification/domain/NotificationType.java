package com.careercompanion.recruitment.notification.domain;

public enum NotificationType {
    NEW_APPLICATION(NotificationSourceType.APPLICATION_EVENT),
    APPLICATION_SCREENING(NotificationSourceType.APPLICATION_EVENT),
    APPLICATION_INTERVIEW_STAGE(NotificationSourceType.APPLICATION_EVENT),
    APPLICATION_OFFER(NotificationSourceType.APPLICATION_EVENT),
    APPLICATION_REJECTED(NotificationSourceType.APPLICATION_EVENT),
    APPLICATION_WITHDRAWN(NotificationSourceType.APPLICATION_EVENT),
    INTERVIEW_SCHEDULED(NotificationSourceType.INTERVIEW_EVENT),
    INTERVIEW_RESCHEDULED(NotificationSourceType.INTERVIEW_EVENT),
    INTERVIEW_CONFIRMED(NotificationSourceType.INTERVIEW_EVENT),
    INTERVIEW_DECLINED(NotificationSourceType.INTERVIEW_EVENT),
    INTERVIEW_COMPLETED(NotificationSourceType.INTERVIEW_EVENT),
    INTERVIEW_CANCELLED(NotificationSourceType.INTERVIEW_EVENT),
    INTERVIEW_NO_SHOW(NotificationSourceType.INTERVIEW_EVENT),
    INTERVIEW_AUTO_CANCELLED(NotificationSourceType.INTERVIEW_EVENT),
    COMMUNITY_POST_LIKED(NotificationSourceType.COMMUNITY_INTERACTION),
    COMMUNITY_POST_COMMENTED(NotificationSourceType.COMMUNITY_INTERACTION),
    COMMUNITY_USER_FOLLOWED(NotificationSourceType.COMMUNITY_INTERACTION),
    SYSTEM_ANNOUNCEMENT(NotificationSourceType.SYSTEM_ANNOUNCEMENT);

    private final NotificationSourceType sourceType;

    NotificationType(NotificationSourceType sourceType) {
        this.sourceType = sourceType;
    }

    public NotificationSourceType sourceType() {
        return sourceType;
    }
}
