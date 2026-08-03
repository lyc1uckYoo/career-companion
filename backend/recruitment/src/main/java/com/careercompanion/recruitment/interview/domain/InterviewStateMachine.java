package com.careercompanion.recruitment.interview.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import static com.careercompanion.recruitment.interview.domain.InterviewAction.AUTO_CANCEL;
import static com.careercompanion.recruitment.interview.domain.InterviewAction.CANCEL;
import static com.careercompanion.recruitment.interview.domain.InterviewAction.COMPLETE;
import static com.careercompanion.recruitment.interview.domain.InterviewAction.CONFIRM;
import static com.careercompanion.recruitment.interview.domain.InterviewAction.DECLINE;
import static com.careercompanion.recruitment.interview.domain.InterviewAction.MARK_NO_SHOW;
import static com.careercompanion.recruitment.interview.domain.InterviewAction.RESCHEDULE;
import static com.careercompanion.recruitment.interview.domain.InterviewAction.SCHEDULE;
import static com.careercompanion.recruitment.interview.domain.InterviewActorType.ENTERPRISE;
import static com.careercompanion.recruitment.interview.domain.InterviewActorType.SYSTEM;
import static com.careercompanion.recruitment.interview.domain.InterviewActorType.USER;
import static com.careercompanion.recruitment.interview.domain.InterviewResponse.CONFIRMED;
import static com.careercompanion.recruitment.interview.domain.InterviewResponse.DECLINED;
import static com.careercompanion.recruitment.interview.domain.InterviewResponse.PENDING;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.CANCELLED;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.COMPLETED;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.NO_SHOW;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.SCHEDULED;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.ACTOR_NOT_ALLOWED;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.CANCELLATION_REASON_REQUIRED;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.DECLINE_REASON_INVALID;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.STATE_CONFLICT;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.TIME_CONFLICT;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.VERSION_CONFLICT;

public final class InterviewStateMachine {

    private InterviewStateMachine() {
    }

    public static InterviewTransition schedule(
            InterviewActorType actorType,
            InterviewDetails details,
            Instant now
    ) {
        requireActor(actorType, ENTERPRISE);
        Instant occurredAt = normalizeNow(now);
        requireFuture(details, occurredAt);
        InterviewState scheduled = new InterviewState(
                SCHEDULED,
                PENDING,
                0,
                details,
                occurredAt,
                occurredAt,
                null
        );
        return new InterviewTransition(
                null,
                scheduled,
                SCHEDULE,
                actorType,
                null
        );
    }

    public static InterviewTransition reschedule(
            InterviewState current,
            long expectedVersion,
            InterviewActorType actorType,
            InterviewDetails details,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                ENTERPRISE,
                now
        );
        requireScheduled(current);
        requireFuture(details, occurredAt);
        return transition(
                current,
                SCHEDULED,
                PENDING,
                details,
                RESCHEDULE,
                actorType,
                null,
                occurredAt
        );
    }

    public static InterviewTransition confirm(
            InterviewState current,
            long expectedVersion,
            InterviewActorType actorType,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                USER,
                now
        );
        if (current.status() != SCHEDULED
                || current.applicantResponse() != PENDING) {
            throw violation(STATE_CONFLICT);
        }
        return transition(
                current,
                SCHEDULED,
                CONFIRMED,
                current.details(),
                CONFIRM,
                actorType,
                null,
                occurredAt
        );
    }

    public static InterviewTransition decline(
            InterviewState current,
            long expectedVersion,
            InterviewActorType actorType,
            String reason,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                USER,
                now
        );
        requireScheduled(current);
        return transition(
                current,
                CANCELLED,
                DECLINED,
                current.details(),
                DECLINE,
                actorType,
                normalizeDeclineReason(reason),
                occurredAt
        );
    }

    public static InterviewTransition complete(
            InterviewState current,
            long expectedVersion,
            InterviewActorType actorType,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                ENTERPRISE,
                now
        );
        requireScheduled(current);
        if (occurredAt.isBefore(current.details().scheduledStartAt())) {
            throw violation(TIME_CONFLICT);
        }
        return transition(
                current,
                COMPLETED,
                current.applicantResponse(),
                current.details(),
                COMPLETE,
                actorType,
                null,
                occurredAt
        );
    }

    public static InterviewTransition cancel(
            InterviewState current,
            long expectedVersion,
            InterviewActorType actorType,
            String reason,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                ENTERPRISE,
                now
        );
        requireScheduled(current);
        return transition(
                current,
                CANCELLED,
                current.applicantResponse(),
                current.details(),
                CANCEL,
                actorType,
                normalizeCancellationReason(reason),
                occurredAt
        );
    }

    public static InterviewTransition markNoShow(
            InterviewState current,
            long expectedVersion,
            InterviewActorType actorType,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                ENTERPRISE,
                now
        );
        requireScheduled(current);
        Instant allowedAt = current.details().scheduledStartAt().plus(
                current.details().durationMinutes(),
                ChronoUnit.MINUTES
        );
        if (occurredAt.isBefore(allowedAt)) {
            throw violation(TIME_CONFLICT);
        }
        return transition(
                current,
                NO_SHOW,
                current.applicantResponse(),
                current.details(),
                MARK_NO_SHOW,
                actorType,
                null,
                occurredAt
        );
    }

    public static InterviewTransition autoCancel(
            InterviewState current,
            long expectedVersion,
            InterviewActorType actorType,
            InterviewAutoCancelReason reason,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                SYSTEM,
                now
        );
        requireScheduled(current);
        if (reason == null) {
            throw violation(InterviewViolation.AUTO_CANCEL_REASON_INVALID);
        }
        return transition(
                current,
                CANCELLED,
                current.applicantResponse(),
                current.details(),
                AUTO_CANCEL,
                actorType,
                reason.eventReason(),
                occurredAt
        );
    }

    private static InterviewTransition transition(
            InterviewState current,
            InterviewStatus status,
            InterviewResponse response,
            InterviewDetails details,
            InterviewAction action,
            InterviewActorType actorType,
            String reason,
            Instant occurredAt
    ) {
        InterviewState after = new InterviewState(
                status,
                response,
                current.version() + 1,
                details,
                current.createdAt(),
                occurredAt,
                status.terminal() ? occurredAt : null
        );
        return new InterviewTransition(
                current,
                after,
                action,
                actorType,
                reason
        );
    }

    private static Instant requireCurrent(
            InterviewState current,
            long expectedVersion,
            InterviewActorType actualActor,
            InterviewActorType expectedActor,
            Instant now
    ) {
        Objects.requireNonNull(current, "current");
        requireActor(actualActor, expectedActor);
        if (expectedVersion < 0 || current.version() != expectedVersion) {
            throw violation(VERSION_CONFLICT);
        }
        Instant occurredAt = normalizeNow(now);
        if (occurredAt.isBefore(current.updatedAt())) {
            throw violation(TIME_CONFLICT);
        }
        return occurredAt;
    }

    private static void requireScheduled(InterviewState current) {
        if (current.status() != SCHEDULED
                || current.applicantResponse() == DECLINED) {
            throw violation(STATE_CONFLICT);
        }
    }

    private static void requireFuture(
            InterviewDetails details,
            Instant now
    ) {
        Objects.requireNonNull(details, "details");
        if (!details.scheduledStartAt().isAfter(now)) {
            throw violation(TIME_CONFLICT);
        }
    }

    private static void requireActor(
            InterviewActorType actual,
            InterviewActorType expected
    ) {
        Objects.requireNonNull(actual, "actorType");
        if (actual != expected) {
            throw violation(ACTOR_NOT_ALLOWED);
        }
    }

    private static Instant normalizeNow(Instant now) {
        return InterviewDetails.truncate(Objects.requireNonNull(now, "now"));
    }

    private static String normalizeCancellationReason(String reason) {
        if (reason == null) {
            throw violation(CANCELLATION_REASON_REQUIRED);
        }
        String normalized = reason.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < 2 || length > 500) {
            throw violation(CANCELLATION_REASON_REQUIRED);
        }
        return normalized;
    }

    private static String normalizeDeclineReason(String reason) {
        if (reason == null) {
            return null;
        }
        String normalized = reason.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < 1 || length > 500) {
            throw violation(DECLINE_REASON_INVALID);
        }
        return normalized;
    }

    private static InterviewRuleException violation(
            InterviewViolation violation
    ) {
        return new InterviewRuleException(violation);
    }
}
