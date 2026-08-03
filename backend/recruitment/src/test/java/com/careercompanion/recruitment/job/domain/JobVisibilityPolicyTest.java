package com.careercompanion.recruitment.job.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.APPROVED;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.REJECTED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus.ACTIVE;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus.DISABLED;
import static com.careercompanion.recruitment.job.domain.EducationLevel.BACHELOR;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.COMPANY_NOT_APPROVED;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.ENTERPRISE_ACCOUNT_INACTIVE;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.EXPIRED;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.NOT_PUBLISHED;
import static com.careercompanion.recruitment.job.domain.EffectiveVisibility.VISIBLE;
import static com.careercompanion.recruitment.job.domain.EmploymentType.FULL_TIME;
import static com.careercompanion.recruitment.job.domain.ExperienceLevel.FRESH_GRADUATE;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.DRAFT;
import static com.careercompanion.recruitment.job.domain.JobLifecycleStatus.PUBLISHED;
import static org.assertj.core.api.Assertions.assertThat;

class JobVisibilityPolicyTest {

    private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");

    @Test
    void returnsVisibleOnlyWhenEveryPredicatePasses() {
        assertThat(JobVisibilityPolicy.evaluate(
                state(PUBLISHED, NOW.plusSeconds(1)),
                APPROVED,
                ACTIVE,
                NOW
        )).isEqualTo(VISIBLE);

        assertThat(JobVisibilityPolicy.evaluate(
                state(PUBLISHED, null),
                APPROVED,
                ACTIVE,
                NOW
        )).isEqualTo(VISIBLE);
    }

    @Test
    void appliesNonVisibilityReasonsInContractPriorityOrder() {
        assertThat(JobVisibilityPolicy.evaluate(
                state(DRAFT, NOW.minusSeconds(1)),
                REJECTED,
                DISABLED,
                NOW
        )).isEqualTo(NOT_PUBLISHED);

        assertThat(JobVisibilityPolicy.evaluate(
                state(PUBLISHED, NOW),
                REJECTED,
                DISABLED,
                NOW
        )).isEqualTo(EXPIRED);

        assertThat(JobVisibilityPolicy.evaluate(
                state(PUBLISHED, NOW.plusSeconds(1)),
                REJECTED,
                DISABLED,
                NOW
        )).isEqualTo(COMPANY_NOT_APPROVED);

        assertThat(JobVisibilityPolicy.evaluate(
                state(PUBLISHED, NOW.plusSeconds(1)),
                APPROVED,
                DISABLED,
                NOW
        )).isEqualTo(ENTERPRISE_ACCOUNT_INACTIVE);
    }

    private static JobState state(
            JobLifecycleStatus status,
            Instant expiresAt
    ) {
        JobContent content = JobContent.create(
                "Java后端工程师",
                FULL_TIME,
                "杭州",
                null,
                15_000,
                25_000,
                null,
                FRESH_GRADUATE,
                BACHELOR,
                null,
                "负责招聘平台后端服务开发与维护。",
                "熟悉Java和Spring Boot开发。",
                null,
                false,
                expiresAt,
                List.of("Java")
        );
        if (status == DRAFT) {
            return new JobState(
                    DRAFT,
                    0,
                    0,
                    null,
                    null,
                    null,
                    null,
                    null,
                    content
            );
        }
        return new JobState(
                PUBLISHED,
                2,
                0,
                0L,
                0L,
                NOW.minusSeconds(200),
                NOW.minusSeconds(100),
                null,
                content
        );
    }
}
