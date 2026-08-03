package com.careercompanion.recruitment.account.admin.application;

import java.time.Instant;
import java.util.List;

public final class AdminAccountViews {

    private AdminAccountViews() {
    }

    public record Page<T>(List<T> items, int page, int size, long total) {
        public Page {
            items = List.copyOf(items);
        }
    }

    public record UserItem(
            long id,
            String username,
            String displayName,
            String status,
            int version,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record UserStatistics(
            long total,
            long active,
            long disabled,
            long newLast7Days
    ) {
    }

    public record AdminItem(
            long id,
            String username,
            String displayName,
            String roleCode,
            String status,
            String maskedPhone,
            String maskedEmail,
            int version,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record OperationLogItem(
            long id,
            String actorType,
            Long actorId,
            String module,
            String action,
            String targetType,
            Long targetId,
            String result,
            String errorCode,
            long durationMs,
            String traceId,
            Instant occurredAt
    ) {
    }
}
