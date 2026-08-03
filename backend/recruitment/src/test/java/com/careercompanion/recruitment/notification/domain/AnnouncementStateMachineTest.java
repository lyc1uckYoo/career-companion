package com.careercompanion.recruitment.notification.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static com.careercompanion.recruitment.notification.domain.AnnouncementAction.CREATE;
import static com.careercompanion.recruitment.notification.domain.AnnouncementAction.PUBLISH;
import static com.careercompanion.recruitment.notification.domain.AnnouncementAction.UPDATE;
import static com.careercompanion.recruitment.notification.domain.AnnouncementAction.WITHDRAW;
import static com.careercompanion.recruitment.notification.domain.AnnouncementActorType.ADMIN;
import static com.careercompanion.recruitment.notification.domain.AnnouncementAudienceType.ALL;
import static com.careercompanion.recruitment.notification.domain.AnnouncementAudienceType.USER_ONE;
import static com.careercompanion.recruitment.notification.domain.AnnouncementStatus.DRAFT;
import static com.careercompanion.recruitment.notification.domain.AnnouncementStatus.PUBLISHED;
import static com.careercompanion.recruitment.notification.domain.AnnouncementStatus.WITHDRAWN;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.AUDIENCE_INVALID;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.CONTENT_INVALID;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.OCCURRED_AT_INVALID;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.STATE_CONFLICT;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.STATE_SNAPSHOT_INVALID;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.VERSION_CONFLICT;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.WITHDRAW_REASON_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnnouncementStateMachineTest {

    private static final Instant NOW = Instant.parse("2026-07-28T02:00:00Z");

    @Test
    void runsCreateUpdatePublishWithdrawLifecycle() {
        AnnouncementTransition created = AnnouncementStateMachine.create(
                content("初始公告", "初始公告正文"),
                ADMIN,
                NOW.plusNanos(999_999)
        );
        assertThat(created.action()).isEqualTo(CREATE);
        assertThat(created.after().status()).isEqualTo(DRAFT);
        assertThat(created.after().version()).isZero();
        assertThat(created.after().createdAt()).isEqualTo(NOW);

        AnnouncementTransition updated = AnnouncementStateMachine.update(
                created.after(),
                0,
                content("更新公告", "更新后的公告正文"),
                ADMIN,
                NOW.plusSeconds(10)
        );
        assertThat(updated.action()).isEqualTo(UPDATE);
        assertThat(updated.after().version()).isEqualTo(1);
        assertThat(updated.after().content().title()).isEqualTo("更新公告");

        AnnouncementTransition published = AnnouncementStateMachine.publish(
                updated.after(),
                1,
                ADMIN,
                NOW.plusSeconds(20)
        );
        assertThat(published.action()).isEqualTo(PUBLISH);
        assertThat(published.after().status()).isEqualTo(PUBLISHED);
        assertThat(published.after().publishedAt())
                .isEqualTo(NOW.plusSeconds(20));

        AnnouncementTransition withdrawn = AnnouncementStateMachine.withdraw(
                published.after(),
                2,
                ADMIN,
                "  信息已过期  ",
                NOW.plusSeconds(30)
        );
        assertThat(withdrawn.action()).isEqualTo(WITHDRAW);
        assertThat(withdrawn.after().status()).isEqualTo(WITHDRAWN);
        assertThat(withdrawn.after().version()).isEqualTo(3);
        assertThat(withdrawn.reason()).isEqualTo("信息已过期");
        assertThat(withdrawn.contentHash())
                .isEqualTo(withdrawn.after().content().contentHash());
    }

    @Test
    void emitsCanonicalJsonAndStableUtf8Hash() {
        AnnouncementContent content = new AnnouncementContent(
                "系统 \"公告\"",
                "第一行\n第二行",
                USER_ONE,
                1013L
        );

        assertThat(content.canonicalJson()).isEqualTo(
                "{\"title\":\"系统 \\\"公告\\\"\","
                        + "\"content\":\"第一行\\n第二行\","
                        + "\"audienceType\":\"USER_ONE\","
                        + "\"targetPrincipalId\":1013}"
        );
        assertThat(content.contentHash()).isEqualTo(
                "7c7ca2b86e110eaa5500e78297480622"
                        + "b166b6193d0714ff0ddc1defdba3c7c1"
        );
    }

    @Test
    void rejectsInvalidContentAudienceAndReason() {
        assertViolation(
                () -> new AnnouncementContent("A", "有效正文", ALL, null),
                CONTENT_INVALID
        );
        assertViolation(
                () -> new AnnouncementContent(
                        "有效标题",
                        "有效正文",
                        ALL,
                        1013L
                ),
                AUDIENCE_INVALID
        );
        AnnouncementState published = AnnouncementStateMachine.publish(
                AnnouncementStateMachine.create(
                        content("有效标题", "有效正文"),
                        ADMIN,
                        NOW
                ).after(),
                0,
                ADMIN,
                NOW.plusSeconds(1)
        ).after();
        assertViolation(
                () -> AnnouncementStateMachine.withdraw(
                        published,
                        1,
                        ADMIN,
                        "A",
                        NOW.plusSeconds(2)
                ),
                WITHDRAW_REASON_REQUIRED
        );
    }

    @Test
    void rejectsWrongStateVersionAndClock() {
        AnnouncementState draft = AnnouncementStateMachine.create(
                content("有效标题", "有效正文"),
                ADMIN,
                NOW
        ).after();
        assertViolation(
                () -> AnnouncementStateMachine.publish(
                        draft,
                        1,
                        ADMIN,
                        NOW.plusSeconds(1)
                ),
                VERSION_CONFLICT
        );
        AnnouncementState published = AnnouncementStateMachine.publish(
                draft,
                0,
                ADMIN,
                NOW.plusSeconds(1)
        ).after();
        assertViolation(
                () -> AnnouncementStateMachine.update(
                        published,
                        1,
                        content("不能更新", "已发布不能更新"),
                        ADMIN,
                        NOW.plusSeconds(2)
                ),
                STATE_CONFLICT
        );
        assertViolation(
                () -> AnnouncementStateMachine.withdraw(
                        published,
                        1,
                        ADMIN,
                        "撤回原因",
                        NOW
                ),
                OCCURRED_AT_INVALID
        );
    }

    @Test
    void rejectsInvalidStateSnapshots() {
        assertViolation(
                () -> new AnnouncementState(
                        DRAFT,
                        0,
                        content("有效标题", "有效正文"),
                        NOW,
                        NOW,
                        NOW,
                        null
                ),
                STATE_SNAPSHOT_INVALID
        );
    }

    private static AnnouncementContent content(String title, String body) {
        return new AnnouncementContent(title, body, ALL, null);
    }

    private static void assertViolation(
            Runnable action,
            AnnouncementViolation expected
    ) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(
                        AnnouncementRuleException.class,
                        exception -> assertThat(exception.violation())
                                .isEqualTo(expected)
                );
    }
}
