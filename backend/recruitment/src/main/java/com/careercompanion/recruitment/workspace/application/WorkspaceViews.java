package com.careercompanion.recruitment.workspace.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class WorkspaceViews {

    private WorkspaceViews() {
    }

    public record Note(
            long id,
            String content,
            int version,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record Workspace(
            long applicationId,
            String applicationStatus,
            long jobId,
            String jobTitle,
            long companyId,
            String companyName,
            String remark,
            Instant reminderAt,
            String recapOutcome,
            Instant recapCompletedAt,
            int version,
            List<Note> notes
    ) {
        public Workspace {
            notes = List.copyOf(notes);
        }
    }

    public record StatusCounts(
            long SUBMITTED,
            long SCREENING,
            long INTERVIEW,
            long OFFER,
            long REJECTED,
            long WITHDRAWN
    ) {
    }

    public record NextInterview(
            long interviewId,
            long applicationId,
            String jobTitle,
            String companyName,
            Instant scheduledStartAt,
            String method
    ) {
    }

    public record RecentApplication(
            long applicationId,
            String status,
            String jobTitle,
            String companyName,
            Instant updatedAt
    ) {
    }

    public record Reminder(
            long applicationId,
            String status,
            String jobTitle,
            String companyName,
            Instant reminderAt
    ) {
    }

    public record Dashboard(
            StatusCounts statusCounts,
            long totalApplications,
            long thisWeekApplications,
            long lastWeekApplications,
            long weeklyChangePercent,
            long scheduledInterviewCount,
            NextInterview nextInterview,
            long offerCount,
            long favoriteCount,
            long newFavoriteCount7Days,
            List<RecentApplication> recentApplications,
            List<Reminder> reminders
    ) {
        public Dashboard {
            recentApplications = List.copyOf(recentApplications);
            reminders = List.copyOf(reminders);
        }
    }

    public record TrendPoint(LocalDate date, long count) {
    }

    public record RecapItem(
            long applicationId,
            String applicationStatus,
            String jobTitle,
            String companyName,
            String outcome,
            Instant completedAt,
            String remark
    ) {
    }

    public record RecapPage(
            List<RecapItem> items,
            int page,
            int size,
            long total
    ) {
        public RecapPage {
            items = List.copyOf(items);
        }
    }

    public record RecapSummary(
            long totalCompleted,
            long offersReceived,
            long onboarded,
            long offerRate
    ) {
    }
}
