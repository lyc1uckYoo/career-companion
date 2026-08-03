package com.careercompanion.recruitment.notification.domain;

import java.time.Instant;
import java.util.Objects;

import static com.careercompanion.recruitment.notification.domain.AnnouncementAction.CREATE;
import static com.careercompanion.recruitment.notification.domain.AnnouncementAction.PUBLISH;
import static com.careercompanion.recruitment.notification.domain.AnnouncementAction.UPDATE;
import static com.careercompanion.recruitment.notification.domain.AnnouncementAction.WITHDRAW;
import static com.careercompanion.recruitment.notification.domain.AnnouncementActorType.ADMIN;
import static com.careercompanion.recruitment.notification.domain.AnnouncementStatus.DRAFT;
import static com.careercompanion.recruitment.notification.domain.AnnouncementStatus.PUBLISHED;
import static com.careercompanion.recruitment.notification.domain.AnnouncementStatus.WITHDRAWN;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.ACTOR_NOT_ALLOWED;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.OCCURRED_AT_INVALID;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.STATE_CONFLICT;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.VERSION_CONFLICT;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.WITHDRAW_REASON_REQUIRED;

public final class AnnouncementStateMachine {

    private AnnouncementStateMachine() {
    }

    public static AnnouncementTransition create(
            AnnouncementContent content,
            AnnouncementActorType actorType,
            Instant now
    ) {
        requireActor(actorType);
        Instant occurredAt = normalizeNow(now);
        AnnouncementState created = new AnnouncementState(
                DRAFT,
                0,
                Objects.requireNonNull(content, "content"),
                occurredAt,
                occurredAt,
                null,
                null
        );
        return transition(
                null,
                created,
                CREATE,
                actorType,
                null
        );
    }

    public static AnnouncementTransition update(
            AnnouncementState current,
            long expectedVersion,
            AnnouncementContent content,
            AnnouncementActorType actorType,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                now
        );
        requireStatus(current, DRAFT);
        AnnouncementState updated = new AnnouncementState(
                DRAFT,
                current.version() + 1,
                Objects.requireNonNull(content, "content"),
                current.createdAt(),
                occurredAt,
                null,
                null
        );
        return transition(
                current,
                updated,
                UPDATE,
                actorType,
                null
        );
    }

    public static AnnouncementTransition publish(
            AnnouncementState current,
            long expectedVersion,
            AnnouncementActorType actorType,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                now
        );
        requireStatus(current, DRAFT);
        AnnouncementState published = new AnnouncementState(
                PUBLISHED,
                current.version() + 1,
                current.content(),
                current.createdAt(),
                occurredAt,
                occurredAt,
                null
        );
        return transition(
                current,
                published,
                PUBLISH,
                actorType,
                null
        );
    }

    public static AnnouncementTransition withdraw(
            AnnouncementState current,
            long expectedVersion,
            AnnouncementActorType actorType,
            String reason,
            Instant now
    ) {
        Instant occurredAt = requireCurrent(
                current,
                expectedVersion,
                actorType,
                now
        );
        requireStatus(current, PUBLISHED);
        String normalizedReason = normalizeWithdrawReason(reason);
        AnnouncementState withdrawn = new AnnouncementState(
                WITHDRAWN,
                current.version() + 1,
                current.content(),
                current.createdAt(),
                occurredAt,
                current.publishedAt(),
                occurredAt
        );
        return transition(
                current,
                withdrawn,
                WITHDRAW,
                actorType,
                normalizedReason
        );
    }

    private static AnnouncementTransition transition(
            AnnouncementState before,
            AnnouncementState after,
            AnnouncementAction action,
            AnnouncementActorType actorType,
            String reason
    ) {
        return new AnnouncementTransition(
                before,
                after,
                action,
                actorType,
                reason,
                after.content().contentHash()
        );
    }

    private static Instant requireCurrent(
            AnnouncementState current,
            long expectedVersion,
            AnnouncementActorType actorType,
            Instant now
    ) {
        Objects.requireNonNull(current, "current");
        requireActor(actorType);
        if (expectedVersion < 0 || current.version() != expectedVersion) {
            throw violation(VERSION_CONFLICT);
        }
        Instant occurredAt = normalizeNow(now);
        if (occurredAt.isBefore(current.updatedAt())) {
            throw violation(OCCURRED_AT_INVALID);
        }
        return occurredAt;
    }

    private static void requireStatus(
            AnnouncementState current,
            AnnouncementStatus status
    ) {
        if (current.status() != status) {
            throw violation(STATE_CONFLICT);
        }
    }

    private static void requireActor(AnnouncementActorType actorType) {
        Objects.requireNonNull(actorType, "actorType");
        if (actorType != ADMIN) {
            throw violation(ACTOR_NOT_ALLOWED);
        }
    }

    private static Instant normalizeNow(Instant now) {
        return AnnouncementState.truncate(Objects.requireNonNull(now, "now"));
    }

    private static String normalizeWithdrawReason(String reason) {
        if (reason == null) {
            throw violation(WITHDRAW_REASON_REQUIRED);
        }
        String normalized = reason.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < 2 || length > 500) {
            throw violation(WITHDRAW_REASON_REQUIRED);
        }
        return normalized;
    }

    private static AnnouncementRuleException violation(
            AnnouncementViolation violation
    ) {
        return new AnnouncementRuleException(violation);
    }
}
