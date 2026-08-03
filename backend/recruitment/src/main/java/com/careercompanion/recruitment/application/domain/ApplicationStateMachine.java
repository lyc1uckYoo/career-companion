package com.careercompanion.recruitment.application.domain;

import java.time.Instant;
import java.util.Objects;

import static com.careercompanion.recruitment.application.domain.ApplicationAction.ENTER_INTERVIEW;
import static com.careercompanion.recruitment.application.domain.ApplicationAction.MAKE_OFFER;
import static com.careercompanion.recruitment.application.domain.ApplicationAction.REJECT;
import static com.careercompanion.recruitment.application.domain.ApplicationAction.START_SCREENING;
import static com.careercompanion.recruitment.application.domain.ApplicationAction.SUBMIT;
import static com.careercompanion.recruitment.application.domain.ApplicationAction.WITHDRAW;
import static com.careercompanion.recruitment.application.domain.ApplicationActorType.ENTERPRISE;
import static com.careercompanion.recruitment.application.domain.ApplicationActorType.USER;
import static com.careercompanion.recruitment.application.domain.ApplicationStatus.INTERVIEW;
import static com.careercompanion.recruitment.application.domain.ApplicationStatus.OFFER;
import static com.careercompanion.recruitment.application.domain.ApplicationStatus.REJECTED;
import static com.careercompanion.recruitment.application.domain.ApplicationStatus.SCREENING;
import static com.careercompanion.recruitment.application.domain.ApplicationStatus.SUBMITTED;
import static com.careercompanion.recruitment.application.domain.ApplicationStatus.WITHDRAWN;
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.ACTOR_NOT_ALLOWED;
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.OCCURRED_AT_INVALID;
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.REJECTION_REASON_REQUIRED;
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.STATE_CONFLICT;
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.VERSION_CONFLICT;
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.WITHDRAW_REASON_INVALID;

public final class ApplicationStateMachine {

    private ApplicationStateMachine() {
    }

    public static ApplicationTransition submit(
            ApplicationActorType actorType,
            Instant now
    ) {
        requireActor(actorType, USER);
        Objects.requireNonNull(now, "now");
        ApplicationState submitted = new ApplicationState(
                SUBMITTED,
                0,
                now,
                now,
                null
        );
        return new ApplicationTransition(
                null,
                submitted,
                SUBMIT,
                actorType,
                null
        );
    }

    public static ApplicationTransition startScreening(
            ApplicationState current,
            long expectedVersion,
            ApplicationActorType actorType,
            Instant now
    ) {
        return move(
                current,
                expectedVersion,
                actorType,
                ENTERPRISE,
                SUBMITTED,
                SCREENING,
                START_SCREENING,
                null,
                now
        );
    }

    public static ApplicationTransition enterInterview(
            ApplicationState current,
            long expectedVersion,
            ApplicationActorType actorType,
            Instant now
    ) {
        return move(
                current,
                expectedVersion,
                actorType,
                ENTERPRISE,
                SCREENING,
                INTERVIEW,
                ENTER_INTERVIEW,
                null,
                now
        );
    }

    public static ApplicationTransition makeOffer(
            ApplicationState current,
            long expectedVersion,
            ApplicationActorType actorType,
            Instant now
    ) {
        return move(
                current,
                expectedVersion,
                actorType,
                ENTERPRISE,
                INTERVIEW,
                OFFER,
                MAKE_OFFER,
                null,
                now
        );
    }

    public static ApplicationTransition reject(
            ApplicationState current,
            long expectedVersion,
            ApplicationActorType actorType,
            String reason,
            Instant now
    ) {
        requireCurrent(current, expectedVersion, now);
        requireActor(actorType, ENTERPRISE);
        if (current.status() != SUBMITTED
                && current.status() != SCREENING
                && current.status() != INTERVIEW) {
            throw violation(STATE_CONFLICT);
        }
        String normalizedReason = normalizeRejectReason(reason);
        return transition(
                current,
                REJECTED,
                REJECT,
                actorType,
                normalizedReason,
                now
        );
    }

    public static ApplicationTransition withdraw(
            ApplicationState current,
            long expectedVersion,
            ApplicationActorType actorType,
            String reason,
            Instant now
    ) {
        requireCurrent(current, expectedVersion, now);
        requireActor(actorType, USER);
        if (current.status() != SUBMITTED
                && current.status() != SCREENING
                && current.status() != INTERVIEW
                && current.status() != OFFER) {
            throw violation(STATE_CONFLICT);
        }
        String normalizedReason = normalizeWithdrawReason(reason);
        return transition(
                current,
                WITHDRAWN,
                WITHDRAW,
                actorType,
                normalizedReason,
                now
        );
    }

    private static ApplicationTransition move(
            ApplicationState current,
            long expectedVersion,
            ApplicationActorType actorType,
            ApplicationActorType expectedActor,
            ApplicationStatus expectedStatus,
            ApplicationStatus targetStatus,
            ApplicationAction action,
            String reason,
            Instant now
    ) {
        requireCurrent(current, expectedVersion, now);
        requireActor(actorType, expectedActor);
        if (current.status() != expectedStatus) {
            throw violation(STATE_CONFLICT);
        }
        return transition(
                current,
                targetStatus,
                action,
                actorType,
                reason,
                now
        );
    }

    private static ApplicationTransition transition(
            ApplicationState current,
            ApplicationStatus targetStatus,
            ApplicationAction action,
            ApplicationActorType actorType,
            String reason,
            Instant now
    ) {
        ApplicationState after = new ApplicationState(
                targetStatus,
                current.version() + 1,
                current.submittedAt(),
                now,
                targetStatus.terminal() ? now : null
        );
        return new ApplicationTransition(
                current,
                after,
                action,
                actorType,
                reason
        );
    }

    private static void requireCurrent(
            ApplicationState current,
            long expectedVersion,
            Instant now
    ) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(now, "now");
        if (expectedVersion < 0 || current.version() != expectedVersion) {
            throw violation(VERSION_CONFLICT);
        }
        if (now.isBefore(current.updatedAt())) {
            throw violation(OCCURRED_AT_INVALID);
        }
    }

    private static void requireActor(
            ApplicationActorType actual,
            ApplicationActorType expected
    ) {
        Objects.requireNonNull(actual, "actorType");
        if (actual != expected) {
            throw violation(ACTOR_NOT_ALLOWED);
        }
    }

    private static String normalizeRejectReason(String reason) {
        if (reason == null) {
            throw violation(REJECTION_REASON_REQUIRED);
        }
        String normalized = reason.trim();
        if (normalized.length() < 2 || normalized.length() > 500) {
            throw violation(REJECTION_REASON_REQUIRED);
        }
        return normalized;
    }

    private static String normalizeWithdrawReason(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            return null;
        }
        String normalized = reason.trim();
        if (normalized.length() > 500) {
            throw violation(WITHDRAW_REASON_INVALID);
        }
        return normalized;
    }

    private static ApplicationRuleException violation(
            ApplicationViolation violation
    ) {
        return new ApplicationRuleException(violation);
    }
}
