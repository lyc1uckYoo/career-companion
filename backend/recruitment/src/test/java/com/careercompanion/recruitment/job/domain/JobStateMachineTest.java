package com.careercompanion.recruitment.job.domain;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.APPROVED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus.ACTIVE;
import static com.careercompanion.recruitment.job.domain.EducationLevel.BACHELOR;
import static com.careercompanion.recruitment.job.domain.EmploymentType.FULL_TIME;
import static com.careercompanion.recruitment.job.domain.ExperienceLevel.FRESH_GRADUATE;
import static com.careercompanion.recruitment.job.domain.JobEventType.APPROVE;
import static com.careercompanion.recruitment.job.domain.JobEventType.REJECT;
import static com.careercompanion.recruitment.job.domain.JobEventType.RENEW;
import static com.careercompanion.recruitment.job.domain.JobEventType.REPUBLISH;
import static com.careercompanion.recruitment.job.domain.JobEventType.SUBMIT_REVIEW;
import static com.careercompanion.recruitment.job.domain.JobEventType.UPDATE_CONTENT;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.DRAFT;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.OFFLINE;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.PENDING_REVIEW;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.PUBLISHED;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.REJECTED;
import static com.careercompanion.recruitment.job.domain.JobViolation.COMPANY_NOT_APPROVED;
import static com.careercompanion.recruitment.job.domain.JobViolation.ENTERPRISE_ACCOUNT_INACTIVE;
import static com.careercompanion.recruitment.job.domain.JobViolation.EXPIRATION_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.REVIEW_CHANGE_REQUIRED;
import static com.careercompanion.recruitment.job.domain.JobViolation.REVIEW_REASON_REQUIRED;
import static com.careercompanion.recruitment.job.domain.JobViolation.REVIEW_VERSION_CONFLICT;
import static com.careercompanion.recruitment.job.domain.JobViolation.STATE_SNAPSHOT_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.STATE_CONFLICT;
import static com.careercompanion.recruitment.job.domain.JobViolation.VERSION_CONFLICT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobStateMachineTest {

    private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
    private static final Instant FUTURE = Instant.parse("2030-02-01T00:00:00Z");

    @Test
    void completesCreateSubmitApproveOfflineAndRepublishFlow() {
        JobTransition created = JobStateMachine.create(
                completeContent("Java后端工程师", FUTURE),
                APPROVED,
                ACTIVE,
                NOW
        );
        assertThat(created.before()).isNull();
        assertThat(created.after().lifecycleStatus()).isEqualTo(DRAFT);
        assertThat(created.after().version()).isZero();
        assertThat(created.after().contentVersion()).isZero();

        JobTransition submitted = JobStateMachine.submitReview(
                created.after(),
                0,
                APPROVED,
                ACTIVE,
                NOW
        );
        assertTransition(submitted, SUBMIT_REVIEW, PENDING_REVIEW, 1, 0);
        assertThat(submitted.after().submittedContentVersion()).isZero();

        JobTransition approved = JobStateMachine.approve(
                submitted.after(),
                1,
                0,
                " 审核通过 ",
                APPROVED,
                ACTIVE,
                NOW.plusSeconds(60)
        );
        assertTransition(approved, APPROVE, PUBLISHED, 2, 0);
        assertThat(approved.after().approvedContentVersion()).isZero();
        assertThat(approved.reason()).isEqualTo("审核通过");

        JobTransition offline = JobStateMachine.offline(
                approved.after(),
                2,
                " 招聘名额已满 ",
                APPROVED,
                ACTIVE,
                NOW.plusSeconds(120)
        );
        assertTransition(
                offline,
                JobEventType.OFFLINE,
                JobLifecycleStatus.OFFLINE,
                3,
                0
        );
        assertThat(offline.reason()).isEqualTo("招聘名额已满");

        JobTransition republished = JobStateMachine.republish(
                offline.after(),
                3,
                FUTURE.plusSeconds(3600),
                APPROVED,
                ACTIVE,
                NOW.plusSeconds(180)
        );
        assertTransition(republished, REPUBLISH, PUBLISHED, 4, 0);
        assertThat(republished.after().offlineAt()).isNull();
        assertThat(republished.after().content().expiresAt())
                .isEqualTo(FUTURE.plusSeconds(3600));
    }

    @Test
    void treatsNormalizedNoOpAsReadAndContentChangeAsNewDraftVersion() {
        JobState draft = JobStateMachine.create(
                completeContent("Java后端工程师", FUTURE),
                APPROVED,
                ACTIVE,
                NOW
        ).after();

        JobTransition unchanged = JobStateMachine.updateContent(
                draft,
                0,
                completeContent(" Java后端工程师 ", FUTURE),
                APPROVED,
                ACTIVE,
                NOW
        );
        assertThat(unchanged.changed()).isFalse();
        assertThat(unchanged.after()).isSameAs(draft);

        JobTransition changed = JobStateMachine.updateContent(
                draft,
                0,
                completeContent("AI应用工程师", FUTURE),
                APPROVED,
                ACTIVE,
                NOW
        );
        assertTransition(changed, UPDATE_CONTENT, DRAFT, 1, 1);
        assertThat(changed.after().submittedContentVersion()).isNull();
        assertThat(changed.after().approvedContentVersion()).isNull();
    }

    @Test
    void requiresActualChangeBeforeRejectedJobCanBeResubmitted() {
        JobState pending = pendingState();
        JobTransition rejected = JobStateMachine.reject(
                pending,
                1,
                0,
                " 职位职责需要补充 ",
                APPROVED,
                ACTIVE
        );
        assertTransition(rejected, REJECT, REJECTED, 2, 0);
        assertThat(rejected.reason()).isEqualTo("职位职责需要补充");

        assertViolation(
                () -> JobStateMachine.submitReview(
                        rejected.after(),
                        2,
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                REVIEW_CHANGE_REQUIRED
        );

        JobTransition changed = JobStateMachine.updateContent(
                rejected.after(),
                2,
                completeContent("高级Java后端工程师", FUTURE),
                APPROVED,
                ACTIVE,
                NOW
        );
        JobTransition resubmitted = JobStateMachine.submitReview(
                changed.after(),
                3,
                APPROVED,
                ACTIVE,
                NOW.plusSeconds(60)
        );
        assertTransition(resubmitted, SUBMIT_REVIEW, PENDING_REVIEW, 4, 1);
        assertThat(resubmitted.after().submittedContentVersion()).isEqualTo(1);
    }

    @Test
    void validatesOptimisticAndSubmittedContentVersions() {
        JobState pending = pendingState();

        assertViolation(
                () -> JobStateMachine.approve(
                        pending,
                        0,
                        0,
                        null,
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                VERSION_CONFLICT
        );
        assertViolation(
                () -> JobStateMachine.approve(
                        pending,
                        1,
                        1,
                        null,
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                REVIEW_VERSION_CONFLICT
        );
    }

    @Test
    void renewsOnlyExpiredPublishedApprovedContentWithoutChangingContentVersion() {
        JobContent expired = completeContent(
                "测试开发工程师",
                NOW.minusSeconds(1)
        );
        JobState published = publishedState(expired, 2, 0, 0L);

        JobTransition renewed = JobStateMachine.renew(
                published,
                2,
                null,
                APPROVED,
                ACTIVE,
                NOW
        );
        assertTransition(renewed, RENEW, PUBLISHED, 3, 0);
        assertThat(renewed.after().content().expiresAt()).isNull();

        assertViolation(
                () -> JobStateMachine.renew(
                        publishedState(
                                completeContent("测试开发工程师", FUTURE),
                                2,
                                0,
                                0L
                        ),
                        2,
                        FUTURE.plusSeconds(1),
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                STATE_CONFLICT
        );
    }

    @Test
    void rejectsInvalidOfflineSnapshotsAndIllegalStateActions() {
        assertViolation(
                () -> new JobState(
                        OFFLINE,
                        3,
                        1,
                        0L,
                        0L,
                        NOW.minusSeconds(300),
                        NOW.minusSeconds(200),
                        NOW.minusSeconds(100),
                        completeContent("已变更职位", FUTURE)
                ),
                STATE_SNAPSHOT_INVALID
        );

        JobState offlineWithChangedContent = new JobState(
                DRAFT,
                3,
                1,
                null,
                null,
                null,
                NOW.minusSeconds(200),
                NOW.minusSeconds(100),
                completeContent("已变更职位", FUTURE)
        );
        assertViolation(
                () -> JobStateMachine.republish(
                        offlineWithChangedContent,
                        3,
                        FUTURE,
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                STATE_CONFLICT
        );

        JobState published = publishedState(
                completeContent("Java后端工程师", FUTURE),
                2,
                0,
                0L
        );
        assertViolation(
                () -> JobStateMachine.updateContent(
                        published,
                        2,
                        completeContent("变更标题", FUTURE),
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                STATE_CONFLICT
        );
    }

    @Test
    void rejectsSubmitReviewDecisionAndOfflineFromIllegalPreStates() {
        JobState draft = JobStateMachine.create(
                completeContent("Java后端工程师", FUTURE),
                APPROVED,
                ACTIVE,
                NOW
        ).after();
        JobState published = publishedState(
                completeContent("Java后端工程师", FUTURE),
                2,
                0,
                0L
        );

        assertViolation(
                () -> JobStateMachine.submitReview(
                        published,
                        2,
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                STATE_CONFLICT
        );
        assertViolation(
                () -> JobStateMachine.approve(
                        draft,
                        0,
                        0,
                        null,
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                STATE_CONFLICT
        );
        assertViolation(
                () -> JobStateMachine.reject(
                        draft,
                        0,
                        0,
                        "内容不完整",
                        APPROVED,
                        ACTIVE
                ),
                STATE_CONFLICT
        );
        assertViolation(
                () -> JobStateMachine.offline(
                        draft,
                        0,
                        null,
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                STATE_CONFLICT
        );
    }

    @Test
    void rejectsExpiredCommandsInvalidReasonsAndMissingQualifications() {
        assertViolation(
                () -> JobStateMachine.create(
                        completeContent("过期职位", NOW),
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                EXPIRATION_INVALID
        );
        assertViolation(
                () -> JobStateMachine.reject(
                        pendingState(),
                        1,
                        0,
                        "A",
                        APPROVED,
                        ACTIVE
                ),
                REVIEW_REASON_REQUIRED
        );
        assertViolation(
                () -> JobStateMachine.create(
                        completeContent("企业未通过职位", FUTURE),
                        CompanyReviewStatus.REJECTED,
                        EnterpriseAccountStatus.PENDING_REVIEW,
                        NOW
                ),
                COMPANY_NOT_APPROVED
        );
        assertViolation(
                () -> JobStateMachine.create(
                        completeContent("账号未激活职位", FUTURE),
                        APPROVED,
                        EnterpriseAccountStatus.PENDING_REVIEW,
                        NOW
                ),
                ENTERPRISE_ACCOUNT_INACTIVE
        );
    }

    @Test
    void refusesApprovalWhenSubmittedContentHasExpired() {
        JobState expiredPending = new JobState(
                PENDING_REVIEW,
                1,
                0,
                0L,
                null,
                NOW.minusSeconds(60),
                null,
                null,
                completeContent("审核中已过期职位", NOW)
        );

        assertViolation(
                () -> JobStateMachine.approve(
                        expiredPending,
                        1,
                        0,
                        null,
                        APPROVED,
                        ACTIVE,
                        NOW
                ),
                EXPIRATION_INVALID
        );
    }

    private static JobState pendingState() {
        JobState draft = JobStateMachine.create(
                completeContent("Java后端工程师", FUTURE),
                APPROVED,
                ACTIVE,
                NOW
        ).after();
        return JobStateMachine.submitReview(
                draft,
                0,
                APPROVED,
                ACTIVE,
                NOW.minusSeconds(60)
        ).after();
    }

    private static JobState publishedState(
            JobContent content,
            long version,
            long contentVersion,
            Long approvedContentVersion
    ) {
        return new JobState(
                PUBLISHED,
                version,
                contentVersion,
                contentVersion,
                approvedContentVersion,
                NOW.minusSeconds(300),
                NOW.minusSeconds(200),
                null,
                content
        );
    }

    private static JobContent completeContent(String title, Instant expiresAt) {
        return JobContent.create(
                title,
                FULL_TIME,
                "杭州",
                "未来科技城",
                15_000,
                25_000,
                null,
                FRESH_GRADUATE,
                BACHELOR,
                "计算机相关专业",
                "负责招聘平台后端服务开发与领域能力建设。",
                "熟悉Java、Spring Boot和关系型数据库。",
                "参与接口设计、自动化测试和本地交付。",
                true,
                expiresAt,
                List.of("Java", "Spring Boot")
        );
    }

    private static void assertTransition(
            JobTransition transition,
            JobEventType eventType,
            JobLifecycleStatus status,
            long version,
            long contentVersion
    ) {
        assertThat(transition.changed()).isTrue();
        assertThat(transition.eventType()).isEqualTo(eventType);
        assertThat(transition.after().lifecycleStatus()).isEqualTo(status);
        assertThat(transition.after().version()).isEqualTo(version);
        assertThat(transition.after().contentVersion()).isEqualTo(contentVersion);
    }

    private static void assertViolation(Runnable action, JobViolation expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(JobRuleException.class)
                .extracting(error -> ((JobRuleException) error).violation())
                .isEqualTo(expected);
    }
}
