package com.careercompanion.recruitment.notification.admin.application;

import com.careercompanion.recruitment.notification.domain.AnnouncementAction;
import com.careercompanion.recruitment.notification.domain.AnnouncementActorType;
import com.careercompanion.recruitment.notification.domain.AnnouncementAudienceType;
import com.careercompanion.recruitment.notification.domain.AnnouncementStatus;

import java.util.List;

public final class AdminAnnouncementViews {

    private AdminAnnouncementViews() {
    }

    public record Summary(
            long id,
            String title,
            String contentExcerpt,
            AnnouncementAudienceType audienceType,
            Long targetPrincipalId,
            AnnouncementStatus status,
            long version,
            long createdBy,
            long recipientCount,
            String createdAt,
            String updatedAt,
            String publishedAt,
            String withdrawnAt
    ) {
    }

    public record Detail(
            long id,
            String title,
            String content,
            AnnouncementAudienceType audienceType,
            Long targetPrincipalId,
            AnnouncementStatus status,
            long version,
            long createdBy,
            long recipientCount,
            String createdAt,
            String updatedAt,
            String publishedAt,
            String withdrawnAt,
            List<Event> events
    ) {
        public Detail {
            events = List.copyOf(events);
        }
    }

    public record Event(
            long id,
            AnnouncementAction action,
            AnnouncementStatus beforeStatus,
            AnnouncementStatus afterStatus,
            Long beforeVersion,
            long afterVersion,
            String contentHash,
            AnnouncementAudienceType audienceType,
            Long targetPrincipalId,
            AnnouncementActorType actorType,
            long actorId,
            String reason,
            String occurredAt,
            String traceId
    ) {
    }

    public record Page(
            List<Summary> items,
            int page,
            int size,
            long total
    ) {
        public Page {
            items = List.copyOf(items);
        }
    }
}
