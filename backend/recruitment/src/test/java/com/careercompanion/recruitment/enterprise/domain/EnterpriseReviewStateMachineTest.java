package com.careercompanion.recruitment.enterprise.domain;

import org.junit.jupiter.api.Test;

import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.APPROVED;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.DRAFT;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.REJECTED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus.ACTIVE;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus.DISABLED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision.APPROVE;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision.REJECT;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.ACCOUNT_DISABLED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.ACCOUNT_STATE_CONFLICT;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.DECISION_REQUIRED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.PROFILE_CHANGE_REQUIRED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.PROFILE_VERSION_INVALID;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.REVIEW_IN_PROGRESS;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.REVIEW_STATE_CONFLICT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnterpriseReviewStateMachineTest {

    private static final CompanyReviewStatus REVIEW_PENDING =
            CompanyReviewStatus.PENDING_REVIEW;
    private static final EnterpriseAccountStatus ACCOUNT_PENDING =
            EnterpriseAccountStatus.PENDING_REVIEW;

    @Test
    void submitsDraftWithoutChangingProfileVersion() {
        assertThat(EnterpriseReviewStateMachine.submit(DRAFT, ACCOUNT_PENDING, 4, null))
                .isEqualTo(new EnterpriseReviewTransition(REVIEW_PENDING, ACCOUNT_PENDING));
    }

    @Test
    void resubmitsRejectedOnlyAfterAnActualProfileChange() {
        assertViolation(
                () -> EnterpriseReviewStateMachine.submit(REJECTED, ACCOUNT_PENDING, 4, 4L),
                PROFILE_CHANGE_REQUIRED
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.submit(REJECTED, ACCOUNT_PENDING, 4, null),
                PROFILE_CHANGE_REQUIRED
        );

        assertThat(EnterpriseReviewStateMachine.submit(REJECTED, ACCOUNT_PENDING, 5, 4L))
                .isEqualTo(new EnterpriseReviewTransition(REVIEW_PENDING, ACCOUNT_PENDING));
    }

    @Test
    void rejectsRepeatedOrApprovedSubmission() {
        assertViolation(
                () -> EnterpriseReviewStateMachine.submit(
                        REVIEW_PENDING,
                        ACCOUNT_PENDING,
                        2,
                        null
                ),
                REVIEW_IN_PROGRESS
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.submit(APPROVED, ACTIVE, 2, null),
                REVIEW_STATE_CONFLICT
        );
    }

    @Test
    void approvesAndRejectsOnlyPendingReview() {
        assertThat(EnterpriseReviewStateMachine.decide(REVIEW_PENDING, ACCOUNT_PENDING, APPROVE))
                .isEqualTo(new EnterpriseReviewTransition(APPROVED, ACTIVE));
        assertThat(EnterpriseReviewStateMachine.decide(REVIEW_PENDING, ACCOUNT_PENDING, REJECT))
                .isEqualTo(new EnterpriseReviewTransition(REJECTED, ACCOUNT_PENDING));

        assertViolation(
                () -> EnterpriseReviewStateMachine.decide(DRAFT, ACCOUNT_PENDING, APPROVE),
                REVIEW_STATE_CONFLICT
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.decide(
                        REVIEW_PENDING,
                        ACCOUNT_PENDING,
                        null
                ),
                DECISION_REQUIRED
        );
    }

    @Test
    void approvedProfileChangeReturnsToDraftAndRevokesActiveAccess() {
        assertThat(EnterpriseReviewStateMachine.profileChanged(APPROVED, ACTIVE))
                .isEqualTo(new EnterpriseReviewTransition(DRAFT, ACCOUNT_PENDING));
        assertThat(EnterpriseReviewStateMachine.profileChanged(DRAFT, ACCOUNT_PENDING))
                .isEqualTo(new EnterpriseReviewTransition(DRAFT, ACCOUNT_PENDING));
        assertThat(EnterpriseReviewStateMachine.profileChanged(REJECTED, ACCOUNT_PENDING))
                .isEqualTo(new EnterpriseReviewTransition(REJECTED, ACCOUNT_PENDING));
    }

    @Test
    void pendingProfileIsReadOnlyAndDisabledAccountCannotTransition() {
        assertViolation(
                () -> EnterpriseReviewStateMachine.profileChanged(
                        REVIEW_PENDING,
                        ACCOUNT_PENDING
                ),
                REVIEW_IN_PROGRESS
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.profileChanged(APPROVED, DISABLED),
                ACCOUNT_DISABLED
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.submit(DRAFT, DISABLED, 0, null),
                ACCOUNT_DISABLED
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.decide(REVIEW_PENDING, DISABLED, APPROVE),
                ACCOUNT_DISABLED
        );
    }

    @Test
    void rejectsCrossAggregateStateConflicts() {
        assertViolation(
                () -> EnterpriseReviewStateMachine.profileChanged(APPROVED, ACCOUNT_PENDING),
                ACCOUNT_STATE_CONFLICT
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.submit(DRAFT, ACTIVE, 0, null),
                ACCOUNT_STATE_CONFLICT
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.decide(REVIEW_PENDING, ACTIVE, REJECT),
                ACCOUNT_STATE_CONFLICT
        );
    }

    @Test
    void validatesVersionsAndRecognizesDisabledCrossState() {
        assertViolation(
                () -> EnterpriseReviewStateMachine.submit(DRAFT, ACCOUNT_PENDING, -1, null),
                PROFILE_VERSION_INVALID
        );
        assertViolation(
                () -> EnterpriseReviewStateMachine.submit(REJECTED, ACCOUNT_PENDING, 1, -1L),
                PROFILE_VERSION_INVALID
        );

        assertThat(EnterpriseReviewStateMachine.isConsistent(APPROVED, ACTIVE)).isTrue();
        assertThat(EnterpriseReviewStateMachine.isConsistent(DRAFT, ACCOUNT_PENDING)).isTrue();
        assertThat(EnterpriseReviewStateMachine.isConsistent(REJECTED, DISABLED)).isTrue();
        assertThat(EnterpriseReviewStateMachine.isConsistent(APPROVED, ACCOUNT_PENDING)).isFalse();
    }

    private static void assertViolation(
            Runnable action,
            EnterpriseReviewViolation expected
    ) {
        assertThatThrownBy(action::run)
                .isInstanceOf(EnterpriseReviewRuleException.class)
                .extracting(error -> ((EnterpriseReviewRuleException) error).violation())
                .isEqualTo(expected);
    }
}
