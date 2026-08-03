package com.careercompanion.recruitment.notification.domain;

public record AnnouncementTransition(
        AnnouncementState before,
        AnnouncementState after,
        AnnouncementAction action,
        AnnouncementActorType actorType,
        String reason,
        String contentHash
) {
}
