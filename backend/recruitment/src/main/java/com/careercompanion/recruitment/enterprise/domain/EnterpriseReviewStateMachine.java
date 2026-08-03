package com.careercompanion.recruitment.enterprise.domain;

import java.util.Objects;

import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.ACCOUNT_DISABLED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.ACCOUNT_STATE_CONFLICT;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.DECISION_REQUIRED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.PROFILE_CHANGE_REQUIRED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.PROFILE_VERSION_INVALID;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.REVIEW_IN_PROGRESS;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewViolation.REVIEW_STATE_CONFLICT;

public final class EnterpriseReviewStateMachine {

    private EnterpriseReviewStateMachine() {
    }

    public static EnterpriseReviewTransition profileChanged(
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        requireStatuses(companyStatus, accountStatus);
        requireEnabled(accountStatus);

        if (companyStatus == CompanyReviewStatus.PENDING_REVIEW) {
            throw violation(REVIEW_IN_PROGRESS);
        }

        requireConsistent(companyStatus, accountStatus);
        if (companyStatus == CompanyReviewStatus.APPROVED) {
            return transition(CompanyReviewStatus.DRAFT, EnterpriseAccountStatus.PENDING_REVIEW);
        }
        return transition(companyStatus, EnterpriseAccountStatus.PENDING_REVIEW);
    }

    public static EnterpriseReviewTransition submit(
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            long profileVersion,
            Long latestRejectedProfileVersion
    ) {
        requireStatuses(companyStatus, accountStatus);
        requireValidVersions(profileVersion, latestRejectedProfileVersion);
        requireEnabled(accountStatus);

        if (companyStatus == CompanyReviewStatus.PENDING_REVIEW) {
            throw violation(REVIEW_IN_PROGRESS);
        }
        if (companyStatus == CompanyReviewStatus.APPROVED) {
            throw violation(REVIEW_STATE_CONFLICT);
        }

        requireConsistent(companyStatus, accountStatus);
        if (companyStatus == CompanyReviewStatus.REJECTED
                && (latestRejectedProfileVersion == null
                || profileVersion <= latestRejectedProfileVersion)) {
            throw violation(PROFILE_CHANGE_REQUIRED);
        }
        return transition(
                CompanyReviewStatus.PENDING_REVIEW,
                EnterpriseAccountStatus.PENDING_REVIEW
        );
    }

    public static EnterpriseReviewTransition decide(
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            EnterpriseReviewDecision decision
    ) {
        requireStatuses(companyStatus, accountStatus);
        if (decision == null) {
            throw violation(DECISION_REQUIRED);
        }
        requireEnabled(accountStatus);

        if (companyStatus != CompanyReviewStatus.PENDING_REVIEW) {
            throw violation(REVIEW_STATE_CONFLICT);
        }
        requireConsistent(companyStatus, accountStatus);

        return switch (decision) {
            case APPROVE -> transition(
                    CompanyReviewStatus.APPROVED,
                    EnterpriseAccountStatus.ACTIVE
            );
            case REJECT -> transition(
                    CompanyReviewStatus.REJECTED,
                    EnterpriseAccountStatus.PENDING_REVIEW
            );
        };
    }

    public static boolean isConsistent(
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        requireStatuses(companyStatus, accountStatus);
        if (accountStatus == EnterpriseAccountStatus.DISABLED) {
            return true;
        }
        return switch (companyStatus) {
            case APPROVED -> accountStatus == EnterpriseAccountStatus.ACTIVE;
            case DRAFT, PENDING_REVIEW, REJECTED ->
                    accountStatus == EnterpriseAccountStatus.PENDING_REVIEW;
        };
    }

    private static void requireStatuses(
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        Objects.requireNonNull(companyStatus, "companyStatus");
        Objects.requireNonNull(accountStatus, "accountStatus");
    }

    private static void requireEnabled(EnterpriseAccountStatus accountStatus) {
        if (accountStatus == EnterpriseAccountStatus.DISABLED) {
            throw violation(ACCOUNT_DISABLED);
        }
    }

    private static void requireConsistent(
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        if (!isConsistent(companyStatus, accountStatus)) {
            throw violation(ACCOUNT_STATE_CONFLICT);
        }
    }

    private static void requireValidVersions(
            long profileVersion,
            Long latestRejectedProfileVersion
    ) {
        if (profileVersion < 0
                || (latestRejectedProfileVersion != null
                && latestRejectedProfileVersion < 0)) {
            throw violation(PROFILE_VERSION_INVALID);
        }
    }

    private static EnterpriseReviewTransition transition(
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        return new EnterpriseReviewTransition(companyStatus, accountStatus);
    }

    private static EnterpriseReviewRuleException violation(
            EnterpriseReviewViolation violation
    ) {
        return new EnterpriseReviewRuleException(violation);
    }
}
