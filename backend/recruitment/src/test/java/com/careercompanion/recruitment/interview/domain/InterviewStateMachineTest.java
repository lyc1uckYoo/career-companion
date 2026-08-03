package com.careercompanion.recruitment.interview.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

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
import static com.careercompanion.recruitment.interview.domain.InterviewAutoCancelReason.OFFERED;
import static com.careercompanion.recruitment.interview.domain.InterviewAutoCancelReason.REJECTED;
import static com.careercompanion.recruitment.interview.domain.InterviewAutoCancelReason.WITHDRAWN;
import static com.careercompanion.recruitment.interview.domain.InterviewMethod.ONLINE;
import static com.careercompanion.recruitment.interview.domain.InterviewResponse.CONFIRMED;
import static com.careercompanion.recruitment.interview.domain.InterviewResponse.DECLINED;
import static com.careercompanion.recruitment.interview.domain.InterviewResponse.PENDING;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.CANCELLED;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.COMPLETED;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.NO_SHOW;
import static com.careercompanion.recruitment.interview.domain.InterviewStatus.SCHEDULED;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.ACTOR_NOT_ALLOWED;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.AUTO_CANCEL_REASON_INVALID;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.CANCELLATION_REASON_REQUIRED;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.DECLINE_REASON_INVALID;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.DETAILS_INVALID;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.STATE_CONFLICT;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.STATE_SNAPSHOT_INVALID;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.TIME_CONFLICT;
import static com.careercompanion.recruitment.interview.domain.InterviewViolation.VERSION_CONFLICT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InterviewStateMachineTest {

    private static final Instant NOW = Instant.parse("2026-07-28T02:00:00Z");

    @Test
    void schedulesAndReschedulesWithMillisecondPrecision() {
        InterviewDetails initial = details(NOW.plusSeconds(3600));
        InterviewTransition scheduled = InterviewStateMachine.schedule(
                ENTERPRISE,
                initial,
                NOW.plusNanos(999_999)
        );

        assertThat(scheduled.action()).isEqualTo(SCHEDULE);
        assertThat(scheduled.before()).isNull();
        assertThat(scheduled.after().status()).isEqualTo(SCHEDULED);
        assertThat(scheduled.after().applicantResponse()).isEqualTo(PENDING);
        assertThat(scheduled.after().version()).isZero();
        assertThat(scheduled.after().createdAt()).isEqualTo(NOW);

        InterviewDetails changed = new InterviewDetails(
                NOW.plusSeconds(7200).plusNanos(987_654),
                90,
                ONLINE,
                "  新会议室  ",
                "  改期备注  "
        );
        InterviewTransition rescheduled = InterviewStateMachine.reschedule(
                scheduled.after(),
                0,
                ENTERPRISE,
                changed,
                NOW.plusSeconds(60)
        );

        assertThat(rescheduled.action()).isEqualTo(RESCHEDULE);
        assertThat(rescheduled.after().version()).isEqualTo(1);
        assertThat(rescheduled.after().applicantResponse()).isEqualTo(PENDING);
        assertThat(rescheduled.after().details().scheduledStartAt())
                .isEqualTo(Instant.parse("2026-07-28T04:00:00.000Z"));
        assertThat(rescheduled.after().details().locationDetails())
                .isEqualTo("新会议室");
    }

    @Test
    void confirmsAndDeclinesFromPendingOrConfirmed() {
        InterviewState pending = scheduled();
        InterviewTransition confirmed = InterviewStateMachine.confirm(
                pending,
                0,
                USER,
                NOW.plusSeconds(10)
        );

        assertThat(confirmed.action()).isEqualTo(CONFIRM);
        assertThat(confirmed.after().applicantResponse()).isEqualTo(CONFIRMED);
        assertThat(confirmed.after().status()).isEqualTo(SCHEDULED);

        InterviewTransition declined = InterviewStateMachine.decline(
                confirmed.after(),
                1,
                USER,
                "  时间冲突  ",
                NOW.plusSeconds(20)
        );

        assertThat(declined.action()).isEqualTo(DECLINE);
        assertThat(declined.after().status()).isEqualTo(CANCELLED);
        assertThat(declined.after().applicantResponse()).isEqualTo(DECLINED);
        assertThat(declined.after().terminalAt())
                .isEqualTo(NOW.plusSeconds(20));
        assertThat(declined.reason()).isEqualTo("时间冲突");
    }

    @Test
    void completesCancelsAndMarksNoShowAtExactBoundaries() {
        InterviewState pending = scheduled();

        InterviewTransition completed = InterviewStateMachine.complete(
                pending,
                0,
                ENTERPRISE,
                pending.details().scheduledStartAt()
        );
        assertThat(completed.action()).isEqualTo(COMPLETE);
        assertThat(completed.after().status()).isEqualTo(COMPLETED);
        assertThat(completed.after().applicantResponse()).isEqualTo(PENDING);

        InterviewTransition cancelled = InterviewStateMachine.cancel(
                scheduled(),
                0,
                ENTERPRISE,
                "  企业取消  ",
                NOW.plusSeconds(30)
        );
        assertThat(cancelled.action()).isEqualTo(CANCEL);
        assertThat(cancelled.after().status()).isEqualTo(CANCELLED);
        assertThat(cancelled.reason()).isEqualTo("企业取消");

        Instant ending = scheduled().details().scheduledStartAt()
                .plusSeconds(60L * 60);
        InterviewTransition noShow = InterviewStateMachine.markNoShow(
                scheduled(),
                0,
                ENTERPRISE,
                ending
        );
        assertThat(noShow.action()).isEqualTo(MARK_NO_SHOW);
        assertThat(noShow.after().status()).isEqualTo(NO_SHOW);
    }

    @Test
    void autoCancelUsesOnlyFixedApplicationReasons() {
        assertThat(InterviewStateMachine.autoCancel(
                scheduled(),
                0,
                SYSTEM,
                OFFERED,
                NOW.plusSeconds(20)
        ).reason()).isEqualTo("APPLICATION_OFFERED");
        assertThat(InterviewStateMachine.autoCancel(
                scheduled(),
                0,
                SYSTEM,
                REJECTED,
                NOW.plusSeconds(20)
        ).reason()).isEqualTo("APPLICATION_REJECTED");
        InterviewTransition withdrawn = InterviewStateMachine.autoCancel(
                scheduled(),
                0,
                SYSTEM,
                WITHDRAWN,
                NOW.plusSeconds(20)
        );
        assertThat(withdrawn.action()).isEqualTo(AUTO_CANCEL);
        assertThat(withdrawn.after().status()).isEqualTo(CANCELLED);
        assertThat(withdrawn.reason()).isEqualTo("APPLICATION_WITHDRAWN");
        assertViolation(
                () -> InterviewStateMachine.autoCancel(
                        scheduled(),
                        0,
                        SYSTEM,
                        null,
                        NOW.plusSeconds(20)
                ),
                AUTO_CANCEL_REASON_INVALID
        );
    }

    @Test
    void rejectsWrongActorVersionAndTerminalWrites() {
        assertViolation(
                () -> InterviewStateMachine.confirm(
                        scheduled(),
                        0,
                        ENTERPRISE,
                        NOW.plusSeconds(10)
                ),
                ACTOR_NOT_ALLOWED
        );
        assertViolation(
                () -> InterviewStateMachine.cancel(
                        scheduled(),
                        1,
                        ENTERPRISE,
                        "企业取消",
                        NOW.plusSeconds(10)
                ),
                VERSION_CONFLICT
        );
        InterviewState terminal = InterviewStateMachine.cancel(
                scheduled(),
                0,
                ENTERPRISE,
                "企业取消",
                NOW.plusSeconds(10)
        ).after();
        assertViolation(
                () -> InterviewStateMachine.reschedule(
                        terminal,
                        1,
                        ENTERPRISE,
                        details(NOW.plusSeconds(7200)),
                        NOW.plusSeconds(20)
                ),
                STATE_CONFLICT
        );
    }

    @Test
    void rejectsInvalidClockBoundaries() {
        assertViolation(
                () -> InterviewStateMachine.schedule(
                        ENTERPRISE,
                        details(NOW),
                        NOW
                ),
                TIME_CONFLICT
        );
        assertViolation(
                () -> InterviewStateMachine.reschedule(
                        scheduled(),
                        0,
                        ENTERPRISE,
                        details(NOW.plusSeconds(10)),
                        NOW.plusSeconds(10)
                ),
                TIME_CONFLICT
        );
        assertViolation(
                () -> InterviewStateMachine.complete(
                        scheduled(),
                        0,
                        ENTERPRISE,
                        NOW.plusSeconds(3599)
                ),
                TIME_CONFLICT
        );
        assertViolation(
                () -> InterviewStateMachine.markNoShow(
                        scheduled(),
                        0,
                        ENTERPRISE,
                        NOW.plusSeconds(7199)
                ),
                TIME_CONFLICT
        );
        assertViolation(
                () -> InterviewStateMachine.confirm(
                        scheduled(),
                        0,
                        USER,
                        NOW.minusMillis(1)
                ),
                TIME_CONFLICT
        );
    }

    @Test
    void validatesDetailsReasonsAndStateSnapshots() {
        assertViolation(
                () -> new InterviewDetails(
                        NOW.plusSeconds(1),
                        14,
                        ONLINE,
                        "会议室",
                        null
                ),
                DETAILS_INVALID
        );
        assertViolation(
                () -> new InterviewDetails(
                        NOW.plusSeconds(1),
                        60,
                        ONLINE,
                        " ",
                        null
                ),
                DETAILS_INVALID
        );
        assertViolation(
                () -> InterviewStateMachine.cancel(
                        scheduled(),
                        0,
                        ENTERPRISE,
                        "A",
                        NOW.plusSeconds(10)
                ),
                CANCELLATION_REASON_REQUIRED
        );
        assertViolation(
                () -> InterviewStateMachine.decline(
                        scheduled(),
                        0,
                        USER,
                        " ",
                        NOW.plusSeconds(10)
                ),
                DECLINE_REASON_INVALID
        );
        assertViolation(
                () -> new InterviewState(
                        SCHEDULED,
                        DECLINED,
                        0,
                        details(NOW.plusSeconds(1)),
                        NOW,
                        NOW,
                        null
                ),
                STATE_SNAPSHOT_INVALID
        );
    }

    private static InterviewState scheduled() {
        return InterviewStateMachine.schedule(
                ENTERPRISE,
                details(NOW.plusSeconds(3600)),
                NOW
        ).after();
    }

    private static InterviewDetails details(Instant start) {
        return new InterviewDetails(
                start,
                60,
                ONLINE,
                "https://meet.example.test/interview",
                "技术面试"
        );
    }

    private static void assertViolation(
            Runnable action,
            InterviewViolation expected
    ) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(
                        InterviewRuleException.class,
                        exception -> assertThat(exception.violation())
                                .isEqualTo(expected)
                );
    }
}
