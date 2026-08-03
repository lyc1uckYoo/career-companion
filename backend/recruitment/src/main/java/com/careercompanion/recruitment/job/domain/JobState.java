package com.careercompanion.recruitment.job.domain;

import java.time.Instant;
import java.util.Objects;

import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.DRAFT;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.OFFLINE;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.PENDING_REVIEW;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.PUBLISHED;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.REJECTED;
import static com.careercompanion.recruitment.job.domain.JobViolation.STATE_SNAPSHOT_INVALID;

public record JobState(
        JobLifecycleStatus lifecycleStatus,
        long version,
        long contentVersion,
        Long submittedContentVersion,
        Long approvedContentVersion,
        Instant submittedAt,
        Instant publishedAt,
        Instant offlineAt,
        JobContent content
) {

    public JobState {
        Objects.requireNonNull(lifecycleStatus, "lifecycleStatus");
        Objects.requireNonNull(content, "content");
        if (version < 0
                || contentVersion < 0
                || contentVersion > version
                || exceedsContent(submittedContentVersion, contentVersion)
                || exceedsContent(approvedContentVersion, contentVersion)) {
            throw violation();
        }

        boolean valid = switch (lifecycleStatus) {
            case DRAFT -> submittedContentVersion == null
                    && approvedContentVersion == null
                    && submittedAt == null;
            case PENDING_REVIEW -> equalsVersion(
                    submittedContentVersion,
                    contentVersion
            ) && approvedContentVersion == null && submittedAt != null;
            case PUBLISHED -> equalsVersion(
                    approvedContentVersion,
                    contentVersion
            ) && publishedAt != null;
            case REJECTED -> equalsVersion(
                    submittedContentVersion,
                    contentVersion
            ) && approvedContentVersion == null && submittedAt != null;
            case OFFLINE -> equalsVersion(
                    approvedContentVersion,
                    contentVersion
            ) && publishedAt != null && offlineAt != null;
        };
        if (!valid) {
            throw violation();
        }
    }

    private static boolean exceedsContent(Long candidate, long contentVersion) {
        return candidate != null && (candidate < 0 || candidate > contentVersion);
    }

    private static boolean equalsVersion(Long candidate, long contentVersion) {
        return candidate != null && candidate == contentVersion;
    }

    private static JobRuleException violation() {
        return new JobRuleException(STATE_SNAPSHOT_INVALID);
    }
}
