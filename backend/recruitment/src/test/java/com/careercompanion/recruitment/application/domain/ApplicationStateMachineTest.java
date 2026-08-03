package com.careercompanion.recruitment.application.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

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
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.STATE_SNAPSHOT_INVALID;
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.VERSION_CONFLICT;
import static com.careercompanion.recruitment.application.domain.ApplicationViolation.WITHDRAW_REASON_INVALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationStateMachineTest {

    private static final Instant T0 = Instant.parse("2026-07-28T00:00:00Z");

    @Test
    void followsTheStrictEnterpriseMainlineFromSubmissionToOffer() {
        ApplicationTransition submitted = ApplicationStateMachine.submit(USER, T0);
        assertTransition(submitted, SUBMIT, SUBMITTED, 0, USER, null);

        ApplicationTransition screening = ApplicationStateMachine.startScreening(
                submitted.after(),
                0,
                ENTERPRISE,
                T0.plusSeconds(10)
        );
        assertTransition(
                screening,
                START_SCREENING,
                SCREENING,
                1,
                ENTERPRISE,
                null
        );

        ApplicationTransition interview = ApplicationStateMachine.enterInterview(
                screening.after(),
                1,
                ENTERPRISE,
                T0.plusSeconds(20)
        );
        assertTransition(
                interview,
                ENTER_INTERVIEW,
                INTERVIEW,
                2,
                ENTERPRISE,
                null
        );

        ApplicationTransition offer = ApplicationStateMachine.makeOffer(
                interview.after(),
                2,
                ENTERPRISE,
                T0.plusSeconds(30)
        );
        assertTransition(offer, MAKE_OFFER, OFFER, 3, ENTERPRISE, null);
        assertThat(offer.after().terminalAt()).isNull();
        assertThat(offer.after().submittedAt()).isEqualTo(T0);
    }

    @Test
    void allowsEnterpriseRejectionFromExactlyThreeStages() {
        for (ApplicationState state : List.of(
                stateAt(SUBMITTED, 0),
                stateAt(SCREENING, 1),
                stateAt(INTERVIEW, 2)
        )) {
            ApplicationTransition transition = ApplicationStateMachine.reject(
                    state,
                    state.version(),
                    ENTERPRISE,
                    "  岗位要求不匹配  ",
                    state.updatedAt().plusSeconds(1)
            );

            assertTransition(
                    transition,
                    REJECT,
                    REJECTED,
                    state.version() + 1,
                    ENTERPRISE,
                    "岗位要求不匹配"
            );
            assertThat(transition.after().terminalAt())
                    .isEqualTo(transition.after().updatedAt());
        }

        assertViolation(
                () -> ApplicationStateMachine.reject(
                        stateAt(OFFER, 3),
                        3,
                        ENTERPRISE,
                        "不能撤回已发出的Offer",
                        T0.plusSeconds(4)
                ),
                STATE_CONFLICT
        );
    }

    @Test
    void allowsUserWithdrawalFromEveryNonTerminalStage() {
        for (ApplicationState state : List.of(
                stateAt(SUBMITTED, 0),
                stateAt(SCREENING, 1),
                stateAt(INTERVIEW, 2),
                stateAt(OFFER, 3)
        )) {
            ApplicationTransition transition = ApplicationStateMachine.withdraw(
                    state,
                    state.version(),
                    USER,
                    "  个人计划调整  ",
                    state.updatedAt().plusSeconds(1)
            );

            assertTransition(
                    transition,
                    WITHDRAW,
                    WITHDRAWN,
                    state.version() + 1,
                    USER,
                    "个人计划调整"
            );
        }

        ApplicationTransition noReason = ApplicationStateMachine.withdraw(
                stateAt(SUBMITTED, 0),
                0,
                USER,
                "   ",
                T0.plusSeconds(1)
        );
        assertThat(noReason.reason()).isNull();
    }

    @Test
    void rejectsWrongActorsForAllActions() {
        assertViolation(
                () -> ApplicationStateMachine.submit(ENTERPRISE, T0),
                ACTOR_NOT_ALLOWED
        );
        assertViolation(
                () -> ApplicationStateMachine.startScreening(
                        stateAt(SUBMITTED, 0),
                        0,
                        USER,
                        T0.plusSeconds(1)
                ),
                ACTOR_NOT_ALLOWED
        );
        assertViolation(
                () -> ApplicationStateMachine.enterInterview(
                        stateAt(SCREENING, 1),
                        1,
                        USER,
                        T0.plusSeconds(2)
                ),
                ACTOR_NOT_ALLOWED
        );
        assertViolation(
                () -> ApplicationStateMachine.makeOffer(
                        stateAt(INTERVIEW, 2),
                        2,
                        USER,
                        T0.plusSeconds(3)
                ),
                ACTOR_NOT_ALLOWED
        );
        assertViolation(
                () -> ApplicationStateMachine.reject(
                        stateAt(SUBMITTED, 0),
                        0,
                        USER,
                        "不符合要求",
                        T0.plusSeconds(1)
                ),
                ACTOR_NOT_ALLOWED
        );
        assertViolation(
                () -> ApplicationStateMachine.withdraw(
                        stateAt(SUBMITTED, 0),
                        0,
                        ENTERPRISE,
                        null,
                        T0.plusSeconds(1)
                ),
                ACTOR_NOT_ALLOWED
        );
    }

    @Test
    void rejectsSkippedBackwardSelfAndTerminalTransitions() {
        assertViolation(
                () -> ApplicationStateMachine.enterInterview(
                        stateAt(SUBMITTED, 0),
                        0,
                        ENTERPRISE,
                        T0.plusSeconds(1)
                ),
                STATE_CONFLICT
        );
        assertViolation(
                () -> ApplicationStateMachine.startScreening(
                        stateAt(SCREENING, 1),
                        1,
                        ENTERPRISE,
                        T0.plusSeconds(2)
                ),
                STATE_CONFLICT
        );
        assertViolation(
                () -> ApplicationStateMachine.startScreening(
                        stateAt(INTERVIEW, 2),
                        2,
                        ENTERPRISE,
                        T0.plusSeconds(3)
                ),
                STATE_CONFLICT
        );
        assertViolation(
                () -> ApplicationStateMachine.withdraw(
                        terminalState(REJECTED, 1),
                        1,
                        USER,
                        null,
                        T0.plusSeconds(2)
                ),
                STATE_CONFLICT
        );
        assertViolation(
                () -> ApplicationStateMachine.reject(
                        terminalState(WITHDRAWN, 1),
                        1,
                        ENTERPRISE,
                        "不能复活终态",
                        T0.plusSeconds(2)
                ),
                STATE_CONFLICT
        );
    }

    @Test
    void rejectsStaleVersionsAndNonMonotonicTimes() {
        ApplicationState submitted = stateAt(SUBMITTED, 2);
        assertViolation(
                () -> ApplicationStateMachine.startScreening(
                        submitted,
                        1,
                        ENTERPRISE,
                        T0.plusSeconds(3)
                ),
                VERSION_CONFLICT
        );
        assertViolation(
                () -> ApplicationStateMachine.startScreening(
                        submitted,
                        2,
                        ENTERPRISE,
                        submitted.updatedAt().minusMillis(1)
                ),
                OCCURRED_AT_INVALID
        );
    }

    @Test
    void validatesRejectAndWithdrawReasonBoundaries() {
        assertViolation(
                () -> ApplicationStateMachine.reject(
                        stateAt(SUBMITTED, 0),
                        0,
                        ENTERPRISE,
                        null,
                        T0.plusSeconds(1)
                ),
                REJECTION_REASON_REQUIRED
        );
        assertViolation(
                () -> ApplicationStateMachine.reject(
                        stateAt(SUBMITTED, 0),
                        0,
                        ENTERPRISE,
                        "A",
                        T0.plusSeconds(1)
                ),
                REJECTION_REASON_REQUIRED
        );
        assertViolation(
                () -> ApplicationStateMachine.reject(
                        stateAt(SUBMITTED, 0),
                        0,
                        ENTERPRISE,
                        "R".repeat(501),
                        T0.plusSeconds(1)
                ),
                REJECTION_REASON_REQUIRED
        );
        assertViolation(
                () -> ApplicationStateMachine.withdraw(
                        stateAt(SUBMITTED, 0),
                        0,
                        USER,
                        "W".repeat(501),
                        T0.plusSeconds(1)
                ),
                WITHDRAW_REASON_INVALID
        );
    }

    @Test
    void refusesInvalidPersistedStateSnapshots() {
        assertViolation(
                () -> new ApplicationState(
                        SUBMITTED,
                        -1,
                        T0,
                        T0,
                        null
                ),
                STATE_SNAPSHOT_INVALID
        );
        assertViolation(
                () -> new ApplicationState(
                        SUBMITTED,
                        0,
                        T0,
                        T0,
                        T0
                ),
                STATE_SNAPSHOT_INVALID
        );
        assertViolation(
                () -> new ApplicationState(
                        WITHDRAWN,
                        1,
                        T0,
                        T0.plusSeconds(1),
                        null
                ),
                STATE_SNAPSHOT_INVALID
        );
        assertViolation(
                () -> new ApplicationState(
                        REJECTED,
                        1,
                        T0,
                        T0.plusSeconds(1),
                        T0.plusSeconds(2)
                ),
                STATE_SNAPSHOT_INVALID
        );
    }

    private static ApplicationState stateAt(
            ApplicationStatus status,
            long version
    ) {
        Instant updatedAt = T0.plusSeconds(version);
        return new ApplicationState(status, version, T0, updatedAt, null);
    }

    private static ApplicationState terminalState(
            ApplicationStatus status,
            long version
    ) {
        Instant updatedAt = T0.plusSeconds(version);
        return new ApplicationState(
                status,
                version,
                T0,
                updatedAt,
                updatedAt
        );
    }

    private static void assertTransition(
            ApplicationTransition transition,
            ApplicationAction action,
            ApplicationStatus status,
            long version,
            ApplicationActorType actorType,
            String reason
    ) {
        assertThat(transition.action()).isEqualTo(action);
        assertThat(transition.after().status()).isEqualTo(status);
        assertThat(transition.after().version()).isEqualTo(version);
        assertThat(transition.actorType()).isEqualTo(actorType);
        assertThat(transition.reason()).isEqualTo(reason);
    }

    private static void assertViolation(
            Runnable action,
            ApplicationViolation expected
    ) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApplicationRuleException.class)
                .extracting(error ->
                        ((ApplicationRuleException) error).violation())
                .isEqualTo(expected);
    }
}
