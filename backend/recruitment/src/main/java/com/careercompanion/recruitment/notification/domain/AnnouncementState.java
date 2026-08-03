package com.careercompanion.recruitment.notification.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import static com.careercompanion.recruitment.notification.domain.AnnouncementStatus.DRAFT;
import static com.careercompanion.recruitment.notification.domain.AnnouncementStatus.PUBLISHED;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.STATE_SNAPSHOT_INVALID;

public record AnnouncementState(
        AnnouncementStatus status,
        long version,
        AnnouncementContent content,
        Instant createdAt,
        Instant updatedAt,
        Instant publishedAt,
        Instant withdrawnAt
) {

    public AnnouncementState {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(content, "content");
        createdAt = truncate(Objects.requireNonNull(createdAt, "createdAt"));
        updatedAt = truncate(Objects.requireNonNull(updatedAt, "updatedAt"));
        publishedAt = publishedAt == null ? null : truncate(publishedAt);
        withdrawnAt = withdrawnAt == null ? null : truncate(withdrawnAt);

        boolean validTimes = !updatedAt.isBefore(createdAt)
                && (publishedAt == null || !publishedAt.isBefore(createdAt))
                && (withdrawnAt == null
                || publishedAt != null && !withdrawnAt.isBefore(publishedAt));
        boolean validStateTimes = status == DRAFT
                ? publishedAt == null && withdrawnAt == null
                : status == PUBLISHED
                ? publishedAt != null && withdrawnAt == null
                : publishedAt != null && withdrawnAt != null;
        if (version < 0 || !validTimes || !validStateTimes) {
            throw new AnnouncementRuleException(STATE_SNAPSHOT_INVALID);
        }
    }

    static Instant truncate(Instant value) {
        return value.truncatedTo(ChronoUnit.MILLIS);
    }
}
