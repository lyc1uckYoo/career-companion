package com.careercompanion.recruitment.job.domain;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;

import java.time.Instant;
import java.util.Objects;

import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.COMPANY_NOT_APPROVED;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.ENTERPRISE_ACCOUNT_INACTIVE;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.EXPIRED;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.NOT_PUBLISHED;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.VISIBLE;

public final class JobVisibilityPolicy {

    private JobVisibilityPolicy() {
    }

    public static EffectiveVisibility evaluate(
            JobState job,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant now
    ) {
        Objects.requireNonNull(job, "job");
        Objects.requireNonNull(companyStatus, "companyStatus");
        Objects.requireNonNull(accountStatus, "accountStatus");
        Objects.requireNonNull(now, "now");

        if (job.lifecycleStatus() != JobLifecycleStatus.PUBLISHED) {
            return NOT_PUBLISHED;
        }
        Instant expiresAt = job.content().expiresAt();
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            return EXPIRED;
        }
        if (companyStatus != CompanyReviewStatus.APPROVED) {
            return COMPANY_NOT_APPROVED;
        }
        if (accountStatus != EnterpriseAccountStatus.ACTIVE) {
            return ENTERPRISE_ACCOUNT_INACTIVE;
        }
        return VISIBLE;
    }
}
