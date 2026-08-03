package com.careercompanion.recruitment.job.domain;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;

import java.time.Instant;
import java.util.Objects;

import static com.careercompanion.recruitment.job.domain.JobEventType.APPROVE;
import static com.careercompanion.recruitment.job.domain.JobEventType.CREATE;
import static com.careercompanion.recruitment.job.domain.JobEventType.OFFLINE;
import static com.careercompanion.recruitment.job.domain.JobEventType.REJECT;
import static com.careercompanion.recruitment.job.domain.JobEventType.RENEW;
import static com.careercompanion.recruitment.job.domain.JobEventType.REPUBLISH;
import static com.careercompanion.recruitment.job.domain.JobEventType.SUBMIT_REVIEW;
import static com.careercompanion.recruitment.job.domain.JobEventType.UPDATE_CONTENT;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.DRAFT;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.PENDING_REVIEW;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.PUBLISHED;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.REJECTED;
import static com.careercompanion.recruitment.job.domain.JobViolation.APPROVED_CONTENT_REQUIRED;
import static com.careercompanion.recruitment.job.domain.JobViolation.COMPANY_NOT_APPROVED;
import static com.careercompanion.recruitment.job.domain.JobViolation.CONTENT_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.ENTERPRISE_ACCOUNT_INACTIVE;
import static com.careercompanion.recruitment.job.domain.JobViolation.EXPIRATION_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.REVIEW_CHANGE_REQUIRED;
import static com.careercompanion.recruitment.job.domain.JobViolation.REVIEW_REASON_REQUIRED;
import static com.careercompanion.recruitment.job.domain.JobViolation.REVIEW_VERSION_CONFLICT;
import static com.careercompanion.recruitment.job.domain.JobViolation.STATE_CONFLICT;
import static com.careercompanion.recruitment.job.domain.JobViolation.VERSION_CONFLICT;

public final class JobStateMachine {

    private JobStateMachine() {
    }

    public static JobTransition create(
            JobContent content,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant now
    ) {
        Objects.requireNonNull(content, "content");
        requireQualified(companyStatus, accountStatus);
        requireFutureExpiration(content.expiresAt(), now);
        JobState created = new JobState(
                DRAFT,
                0,
                0,
                null,
                null,
                null,
                null,
                null,
                content
        );
        return new JobTransition(null, created, CREATE, null);
    }

    public static JobTransition updateContent(
            JobState current,
            long expectedVersion,
            JobContent replacement,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant now
    ) {
        requireState(current);
        Objects.requireNonNull(replacement, "replacement");
        requireVersion(current, expectedVersion);
        requireQualified(companyStatus, accountStatus);
        if (current.lifecycleStatus() != DRAFT
                && current.lifecycleStatus() != REJECTED
                && current.lifecycleStatus() != JobLifecycleStatus.OFFLINE) {
            throw violation(STATE_CONFLICT);
        }
        if (current.content().equals(replacement)) {
            return JobTransition.unchanged(current);
        }
        requireFutureExpiration(replacement.expiresAt(), now);

        JobState updated = new JobState(
                DRAFT,
                current.version() + 1,
                current.contentVersion() + 1,
                null,
                null,
                null,
                current.publishedAt(),
                current.offlineAt(),
                replacement
        );
        return transition(current, updated, UPDATE_CONTENT, null);
    }

    public static JobTransition submitReview(
            JobState current,
            long expectedVersion,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant now
    ) {
        requireState(current);
        requireVersion(current, expectedVersion);
        requireQualified(companyStatus, accountStatus);
        if (current.lifecycleStatus() == REJECTED) {
            throw violation(REVIEW_CHANGE_REQUIRED);
        }
        if (current.lifecycleStatus() != DRAFT) {
            throw violation(STATE_CONFLICT);
        }
        current.content().requireComplete();
        requireFutureExpiration(current.content().expiresAt(), now);

        JobState submitted = new JobState(
                PENDING_REVIEW,
                current.version() + 1,
                current.contentVersion(),
                current.contentVersion(),
                null,
                now,
                current.publishedAt(),
                current.offlineAt(),
                current.content()
        );
        return transition(current, submitted, SUBMIT_REVIEW, null);
    }

    public static JobTransition approve(
            JobState current,
            long expectedVersion,
            long submittedContentVersion,
            String reason,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant now
    ) {
        requireReviewDecision(
                current,
                expectedVersion,
                submittedContentVersion,
                companyStatus,
                accountStatus
        );
        current.content().requireComplete();
        requireFutureExpiration(current.content().expiresAt(), now);
        String normalizedReason = normalizeOptionalReason(reason);

        JobState published = new JobState(
                PUBLISHED,
                current.version() + 1,
                current.contentVersion(),
                current.submittedContentVersion(),
                current.contentVersion(),
                current.submittedAt(),
                now,
                null,
                current.content()
        );
        return transition(current, published, APPROVE, normalizedReason);
    }

    public static JobTransition reject(
            JobState current,
            long expectedVersion,
            long submittedContentVersion,
            String reason,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        requireReviewDecision(
                current,
                expectedVersion,
                submittedContentVersion,
                companyStatus,
                accountStatus
        );
        String normalizedReason = normalizeRejectReason(reason);

        JobState rejected = new JobState(
                REJECTED,
                current.version() + 1,
                current.contentVersion(),
                current.submittedContentVersion(),
                null,
                current.submittedAt(),
                current.publishedAt(),
                current.offlineAt(),
                current.content()
        );
        return transition(current, rejected, REJECT, normalizedReason);
    }

    public static JobTransition offline(
            JobState current,
            long expectedVersion,
            String reason,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant now
    ) {
        requireState(current);
        requireVersion(current, expectedVersion);
        requireQualified(companyStatus, accountStatus);
        if (current.lifecycleStatus() != PUBLISHED) {
            throw violation(STATE_CONFLICT);
        }
        String normalizedReason = normalizeOptionalReason(reason);

        JobState offline = new JobState(
                JobLifecycleStatus.OFFLINE,
                current.version() + 1,
                current.contentVersion(),
                current.submittedContentVersion(),
                current.approvedContentVersion(),
                current.submittedAt(),
                current.publishedAt(),
                now,
                current.content()
        );
        return transition(current, offline, OFFLINE, normalizedReason);
    }

    public static JobTransition republish(
            JobState current,
            long expectedVersion,
            Instant newExpiresAt,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant now
    ) {
        requireState(current);
        requireVersion(current, expectedVersion);
        requireQualified(companyStatus, accountStatus);
        if (current.lifecycleStatus() != JobLifecycleStatus.OFFLINE) {
            throw violation(STATE_CONFLICT);
        }
        if (!Objects.equals(
                current.approvedContentVersion(),
                current.contentVersion()
        )) {
            throw violation(APPROVED_CONTENT_REQUIRED);
        }
        requireFutureExpiration(newExpiresAt, now);

        JobState republished = new JobState(
                PUBLISHED,
                current.version() + 1,
                current.contentVersion(),
                current.submittedContentVersion(),
                current.approvedContentVersion(),
                current.submittedAt(),
                now,
                null,
                current.content().withExpiresAt(newExpiresAt)
        );
        return transition(current, republished, REPUBLISH, null);
    }

    public static JobTransition renew(
            JobState current,
            long expectedVersion,
            Instant newExpiresAt,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant now
    ) {
        requireState(current);
        requireVersion(current, expectedVersion);
        requireQualified(companyStatus, accountStatus);
        if (current.lifecycleStatus() != PUBLISHED
                || current.content().expiresAt() == null
                || current.content().expiresAt().isAfter(now)) {
            throw violation(STATE_CONFLICT);
        }
        if (!Objects.equals(
                current.approvedContentVersion(),
                current.contentVersion()
        )) {
            throw violation(APPROVED_CONTENT_REQUIRED);
        }
        requireFutureExpiration(newExpiresAt, now);

        JobState renewed = new JobState(
                PUBLISHED,
                current.version() + 1,
                current.contentVersion(),
                current.submittedContentVersion(),
                current.approvedContentVersion(),
                current.submittedAt(),
                now,
                null,
                current.content().withExpiresAt(newExpiresAt)
        );
        return transition(current, renewed, RENEW, null);
    }

    private static void requireReviewDecision(
            JobState current,
            long expectedVersion,
            long submittedContentVersion,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        requireState(current);
        requireVersion(current, expectedVersion);
        requireQualified(companyStatus, accountStatus);
        if (current.lifecycleStatus() != PENDING_REVIEW) {
            throw violation(STATE_CONFLICT);
        }
        if (current.submittedContentVersion() == null
                || current.submittedContentVersion() != submittedContentVersion
                || current.submittedContentVersion() != current.contentVersion()) {
            throw violation(REVIEW_VERSION_CONFLICT);
        }
    }

    private static void requireState(JobState state) {
        Objects.requireNonNull(state, "state");
    }

    private static void requireVersion(JobState state, long expectedVersion) {
        if (expectedVersion < 0 || state.version() != expectedVersion) {
            throw violation(VERSION_CONFLICT);
        }
    }

    private static void requireQualified(
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        Objects.requireNonNull(companyStatus, "companyStatus");
        Objects.requireNonNull(accountStatus, "accountStatus");
        if (companyStatus != CompanyReviewStatus.APPROVED) {
            throw violation(COMPANY_NOT_APPROVED);
        }
        if (accountStatus != EnterpriseAccountStatus.ACTIVE) {
            throw violation(ENTERPRISE_ACCOUNT_INACTIVE);
        }
    }

    private static void requireFutureExpiration(Instant expiresAt, Instant now) {
        Objects.requireNonNull(now, "now");
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            throw violation(EXPIRATION_INVALID);
        }
    }

    private static String normalizeRejectReason(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw violation(REVIEW_REASON_REQUIRED);
        }
        String normalized = reason.trim();
        if (normalized.length() < 2 || normalized.length() > 500) {
            throw violation(REVIEW_REASON_REQUIRED);
        }
        return normalized;
    }

    private static String normalizeOptionalReason(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            return null;
        }
        String normalized = reason.trim();
        if (normalized.length() > 500) {
            throw violation(CONTENT_INVALID);
        }
        return normalized;
    }

    private static JobTransition transition(
            JobState before,
            JobState after,
            JobEventType eventType,
            String reason
    ) {
        return new JobTransition(before, after, eventType, reason);
    }

    private static JobRuleException violation(JobViolation violation) {
        return new JobRuleException(violation);
    }
}
