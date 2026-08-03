package com.careercompanion.recruitment.notification.application;

import com.careercompanion.recruitment.notification.domain.NotificationActionKind;
import com.careercompanion.recruitment.notification.domain.NotificationCategory;
import com.careercompanion.recruitment.notification.domain.NotificationType;

import java.util.List;

public final class NotificationViews {

    private NotificationViews() {
    }

    public record Summary(
            long id,
            NotificationCategory category,
            NotificationType type,
            String title,
            String contentExcerpt,
            NotificationActionKind actionKind,
            Long actionResourceId,
            String readAt,
            String archivedAt,
            String withdrawnAt,
            String createdAt
    ) {
    }

    public record Detail(
            long id,
            NotificationCategory category,
            NotificationType type,
            String title,
            String content,
            NotificationActionKind actionKind,
            Long actionResourceId,
            String readAt,
            String archivedAt,
            String withdrawnAt,
            String createdAt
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

    public record UnreadCount(long unreadCount) {
    }

    public record ReadAllResult(long updatedCount) {
    }
}
