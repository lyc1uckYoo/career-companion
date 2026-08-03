package com.careercompanion.recruitment.job.admin.application;

import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.job.admin.persistence.AdminJobReviewEventRow;
import com.careercompanion.recruitment.job.admin.persistence.AdminJobReviewMapper;
import com.careercompanion.recruitment.job.admin.persistence.AdminJobReviewRow;
import com.careercompanion.recruitment.job.admin.persistence.AdminJobReviewSummaryRow;
import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobEventType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobTagRow;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminJobReviewServiceTest {

    private static final long JOB_ID = 31002L;
    private static final long COMPANY_ID = 21002L;
    private static final long ACCOUNT_ID = 2002L;
    private static final long ADMIN_ID = 3001L;
    private static final Instant NOW = Instant.parse("2026-07-27T12:00:00Z");
    private static final Instant FUTURE =
            Instant.parse("2026-07-28T12:00:00Z");

    private final AdminJobReviewMapper mapper = mock(AdminJobReviewMapper.class);
    private final AdminJobReviewService service = new AdminJobReviewService(
            mapper,
            Clock.fixed(NOW, ZoneOffset.UTC)
    );

    @Test
    void parsesDefaultQueueAndEscapesKeyword() {
        AdminJobReviewQuery defaultQuery = AdminJobReviewQuery.parse(
                "1",
                "20",
                "100%_=",
                null,
                null,
                null
        );
        AdminJobReviewQuery allStatuses = AdminJobReviewQuery.parse(
                "2",
                "10",
                null,
                " ",
                "full_time",
                " 杭州 "
        );

        assertThat(defaultQuery.status())
                .isEqualTo(JobLifecycleStatus.PENDING_REVIEW);
        assertThat(defaultQuery.keyword()).isEqualTo("100=%=_==");
        assertThat(defaultQuery.pendingReviewOrder()).isTrue();
        assertThat(allStatuses.status()).isNull();
        assertThat(allStatuses.employmentType())
                .isEqualTo(EmploymentType.FULL_TIME);
        assertThat(allStatuses.city()).isEqualTo("杭州");
        assertThat(allStatuses.offset()).isEqualTo(10);

        assertThatThrownBy(() -> AdminJobReviewQuery.parse(
                "0",
                "20",
                null,
                null,
                null,
                null
        )).isInstanceOf(AdminJobReviewException.class)
                .extracting("code")
                .isEqualTo("JOB_VALIDATION_FAILED");
    }

    @Test
    void listsAndMapsAdminQueue() {
        AdminJobReviewQuery query = AdminJobReviewQuery.parse(
                "1",
                "20",
                null,
                null,
                null,
                null
        );
        when(mapper.count(query)).thenReturn(1L);
        when(mapper.findPage(query)).thenReturn(List.of(summaryRow()));

        AdminJobReviewPageView result = service.list(query);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.items()).singleElement().satisfies(item -> {
            assertThat(item.jobId()).isEqualTo(JOB_ID);
            assertThat(item.companyId()).isEqualTo(COMPANY_ID);
            assertThat(item.enterpriseAccountId()).isEqualTo(ACCOUNT_ID);
            assertThat(item.status())
                    .isEqualTo(JobLifecycleStatus.PENDING_REVIEW);
        });
    }

    @Test
    void approvesCurrentSubmittedVersionAndWritesAdminEvent() {
        AdminJobReviewRow pending = row(
                JobLifecycleStatus.PENDING_REVIEW,
                1,
                0L,
                null,
                FUTURE
        );
        AdminJobReviewRow published = row(
                JobLifecycleStatus.PUBLISHED,
                2,
                0L,
                0L,
                FUTURE
        );
        when(mapper.findByIdForUpdate(JOB_ID)).thenReturn(pending);
        when(mapper.findTags(JOB_ID)).thenReturn(tags());
        when(mapper.updateDecision(
                eq(JOB_ID),
                eq(1L),
                eq(0L),
                eq(JobLifecycleStatus.PUBLISHED),
                eq(2L),
                eq(0L),
                eq(NOW),
                eq(null)
        )).thenReturn(1);
        when(mapper.insertEvent(
                eq(JOB_ID),
                eq(JobEventType.APPROVE),
                eq(JobLifecycleStatus.PENDING_REVIEW),
                eq(JobLifecycleStatus.PUBLISHED),
                eq(1L),
                eq(2L),
                eq(0L),
                eq(null),
                eq(PrincipalType.ADMIN),
                eq(ADMIN_ID),
                eq("trace-admin"),
                eq(NOW)
        )).thenReturn(1);
        when(mapper.findById(JOB_ID)).thenReturn(published);
        when(mapper.findRecentEvents(JOB_ID)).thenReturn(List.of(eventRow()));

        AdminJobReviewDetailView result = service.decide(
                ADMIN_ID,
                JOB_ID,
                AdminJobReviewDecisionCommand.parse(
                        "approve",
                        null,
                        1L,
                        0L
                ),
                "trace-admin"
        );

        assertThat(result.status()).isEqualTo(JobLifecycleStatus.PUBLISHED);
        assertThat(result.version()).isEqualTo(2);
        assertThat(result.approvedContentVersion()).isEqualTo(0);
        assertThat(result.events()).singleElement().satisfies(event -> {
            assertThat(event.operatorPrincipalType())
                    .isEqualTo(PrincipalType.ADMIN);
            assertThat(event.operatorPrincipalId()).isEqualTo(ADMIN_ID);
        });
        verify(mapper).insertEvent(
                JOB_ID,
                JobEventType.APPROVE,
                JobLifecycleStatus.PENDING_REVIEW,
                JobLifecycleStatus.PUBLISHED,
                1L,
                2L,
                0L,
                null,
                PrincipalType.ADMIN,
                ADMIN_ID,
                "trace-admin",
                NOW
        );
    }

    @Test
    void rejectsInvalidDecisionReasonAndExpiredApproval() {
        assertThatThrownBy(() -> AdminJobReviewDecisionCommand.parse(
                "reject",
                "x",
                1L,
                0L
        )).isInstanceOf(AdminJobReviewException.class)
                .extracting("code")
                .isEqualTo("JOB_REVIEW_REASON_REQUIRED");

        assertThatThrownBy(() -> AdminJobReviewDecisionCommand.parse(
                "approve",
                "x".repeat(501),
                1L,
                0L
        )).isInstanceOf(AdminJobReviewException.class)
                .extracting("code")
                .isEqualTo("JOB_VALIDATION_FAILED");

        when(mapper.findByIdForUpdate(JOB_ID)).thenReturn(row(
                JobLifecycleStatus.PENDING_REVIEW,
                1,
                0L,
                null,
                NOW
        ));
        when(mapper.findTags(JOB_ID)).thenReturn(tags());

        assertThatThrownBy(() -> service.decide(
                ADMIN_ID,
                JOB_ID,
                AdminJobReviewDecisionCommand.parse(
                        "approve",
                        null,
                        1L,
                        0L
                ),
                "trace-expired"
        )).isInstanceOf(AdminJobReviewException.class)
                .extracting("code")
                .isEqualTo("JOB_REVIEW_EXPIRATION_CONFLICT");
    }

    @Test
    void rejectsUnqualifiedCompanyAndStaleSubmittedVersion() {
        AdminJobReviewRow unqualified = row(
                JobLifecycleStatus.PENDING_REVIEW,
                1,
                0L,
                null,
                FUTURE,
                CompanyReviewStatus.REJECTED,
                EnterpriseAccountStatus.PENDING_REVIEW
        );
        when(mapper.findByIdForUpdate(JOB_ID)).thenReturn(unqualified);

        assertThatThrownBy(() -> service.decide(
                ADMIN_ID,
                JOB_ID,
                AdminJobReviewDecisionCommand.parse(
                        "reject",
                        "资料不符合要求",
                        1L,
                        0L
                ),
                "trace-company"
        )).isInstanceOf(AdminJobReviewException.class)
                .extracting("code")
                .isEqualTo("JOB_COMPANY_NOT_APPROVED");

        AdminJobReviewMapper staleMapper = mock(AdminJobReviewMapper.class);
        AdminJobReviewService staleService = new AdminJobReviewService(
                staleMapper,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
        when(staleMapper.findByIdForUpdate(JOB_ID)).thenReturn(row(
                JobLifecycleStatus.PENDING_REVIEW,
                1,
                0L,
                null,
                FUTURE
        ));
        when(staleMapper.findTags(JOB_ID)).thenReturn(tags());

        assertThatThrownBy(() -> staleService.decide(
                ADMIN_ID,
                JOB_ID,
                AdminJobReviewDecisionCommand.parse(
                        "reject",
                        "资料不符合要求",
                        1L,
                        1L
                ),
                "trace-stale"
        )).isInstanceOf(AdminJobReviewException.class)
                .extracting("code")
                .isEqualTo("JOB_REVIEW_VERSION_CONFLICT");
    }

    private AdminJobReviewSummaryRow summaryRow() {
        return new AdminJobReviewSummaryRow(
                JOB_ID,
                "Java 后端工程师",
                COMPANY_ID,
                "演示科技",
                ACCOUNT_ID,
                "enterprise-active",
                EnterpriseAccountStatus.ACTIVE,
                EmploymentType.FULL_TIME,
                "杭州",
                false,
                JobLifecycleStatus.PENDING_REVIEW,
                1,
                0,
                0L,
                NOW.minusSeconds(60),
                null,
                FUTURE,
                NOW
        );
    }

    private AdminJobReviewRow row(
            JobLifecycleStatus status,
            long version,
            Long submittedContentVersion,
            Long approvedContentVersion,
            Instant expiresAt
    ) {
        return row(
                status,
                version,
                submittedContentVersion,
                approvedContentVersion,
                expiresAt,
                CompanyReviewStatus.APPROVED,
                EnterpriseAccountStatus.ACTIVE
        );
    }

    private AdminJobReviewRow row(
            JobLifecycleStatus status,
            long version,
            Long submittedContentVersion,
            Long approvedContentVersion,
            Instant expiresAt,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus
    ) {
        return new AdminJobReviewRow(
                JOB_ID,
                COMPANY_ID,
                "演示科技",
                companyStatus,
                ACCOUNT_ID,
                "enterprise-active",
                accountStatus,
                "Java 后端工程师",
                EmploymentType.FULL_TIME,
                "杭州",
                "滨江区",
                15000,
                25000,
                null,
                ExperienceLevel.ONE_TO_THREE_YEARS,
                EducationLevel.BACHELOR,
                "计算机相关专业",
                "负责服务端核心业务系统开发",
                "熟悉 Java 与 Spring Boot 开发",
                "参与系统设计与代码评审",
                false,
                status,
                version,
                0,
                submittedContentVersion,
                approvedContentVersion,
                NOW.minusSeconds(60),
                status == JobLifecycleStatus.PUBLISHED ? NOW : null,
                null,
                expiresAt,
                NOW.minusSeconds(3600),
                NOW
        );
    }

    private List<EnterpriseJobTagRow> tags() {
        return List.of(
                new EnterpriseJobTagRow("java", "Java", 0),
                new EnterpriseJobTagRow("spring boot", "Spring Boot", 1)
        );
    }

    private AdminJobReviewEventRow eventRow() {
        return new AdminJobReviewEventRow(
                1,
                JobEventType.APPROVE,
                JobLifecycleStatus.PENDING_REVIEW,
                JobLifecycleStatus.PUBLISHED,
                1L,
                2,
                0,
                null,
                PrincipalType.ADMIN,
                ADMIN_ID,
                "trace-admin",
                NOW
        );
    }
}
