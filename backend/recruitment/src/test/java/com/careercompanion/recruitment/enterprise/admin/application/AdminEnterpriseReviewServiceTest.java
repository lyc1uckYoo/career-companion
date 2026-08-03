package com.careercompanion.recruitment.enterprise.admin.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.enterprise.admin.persistence.AdminEnterpriseReviewDetailRow;
import com.careercompanion.recruitment.enterprise.admin.persistence.AdminEnterpriseReviewHistoryRow;
import com.careercompanion.recruitment.enterprise.admin.persistence.AdminEnterpriseReviewMapper;
import com.careercompanion.recruitment.enterprise.admin.persistence.AdminEnterpriseReviewSummaryRow;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.APPROVED;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.DRAFT;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.PENDING_REVIEW;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.REJECTED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus.ACTIVE;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision.APPROVE;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewDecision.REJECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminEnterpriseReviewServiceTest {

    private static final long COMPANY_ID = 21001L;
    private static final long ACCOUNT_ID = 2001L;
    private static final long ADMIN_ID = 3001L;
    private static final String TRACE_ID =
            "task-0015-unit-enterprise-review-trace";
    private static final EnterpriseAccountStatus ACCOUNT_PENDING =
            EnterpriseAccountStatus.PENDING_REVIEW;

    private final AdminEnterpriseReviewMapper mapper =
            mock(AdminEnterpriseReviewMapper.class);
    private final AdminEnterpriseReviewService service =
            new AdminEnterpriseReviewService(mapper);

    @Test
    void parsesAndValidatesListQueryAndDecisionCommand() {
        AdminEnterpriseReviewQuery query = AdminEnterpriseReviewQuery.parse(
                "2",
                "25",
                "  示例  ",
                "PENDING_REVIEW",
                "PENDING_REVIEW"
        );
        assertThat(query.page()).isEqualTo(2);
        assertThat(query.size()).isEqualTo(25);
        assertThat(query.offset()).isEqualTo(25);
        assertThat(query.keyword()).isEqualTo("示例");
        assertThat(query.reviewStatus()).isEqualTo(PENDING_REVIEW);
        assertThat(query.accountStatus()).isEqualTo(ACCOUNT_PENDING);

        AdminEnterpriseReviewDecisionCommand approve =
                AdminEnterpriseReviewDecisionCommand.parse(
                        "APPROVE",
                        "  ",
                        3L
                );
        assertThat(approve.decision()).isEqualTo(APPROVE);
        assertThat(approve.reason()).isNull();

        AdminEnterpriseReviewDecisionCommand reject =
                AdminEnterpriseReviewDecisionCommand.parse(
                        "REJECT",
                        "  请补充资料  ",
                        3L
                );
        assertThat(reject.reason()).isEqualTo("请补充资料");

        assertCode(
                () -> AdminEnterpriseReviewQuery.parse(
                        "0",
                        "20",
                        null,
                        null,
                        null
                ),
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
        assertCode(
                () -> AdminEnterpriseReviewQuery.parse(
                        "1",
                        "101",
                        null,
                        null,
                        null
                ),
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
        assertCode(
                () -> AdminEnterpriseReviewQuery.parse(
                        "1",
                        "20",
                        null,
                        "UNKNOWN",
                        null
                ),
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
        assertCode(
                () -> AdminEnterpriseReviewDecisionCommand.parse(
                        "UNKNOWN",
                        null,
                        0L
                ),
                "ENTERPRISE_REVIEW_DECISION_INVALID"
        );
        assertCode(
                () -> AdminEnterpriseReviewDecisionCommand.parse(
                        "REJECT",
                        " ",
                        0L
                ),
                "ENTERPRISE_REVIEW_REASON_REQUIRED"
        );
        assertCode(
                () -> AdminEnterpriseReviewDecisionCommand.parse(
                        "APPROVE",
                        null,
                        null
                ),
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
    }

    @Test
    void listsFixedPageAndAvoidsOutOfRangeQuery() {
        AdminEnterpriseReviewQuery firstPage = AdminEnterpriseReviewQuery.parse(
                "1",
                "20",
                null,
                null,
                null
        );
        when(mapper.count(firstPage)).thenReturn(1L);
        when(mapper.findPage(firstPage)).thenReturn(List.of(summary()));

        AdminEnterpriseReviewPageView result = service.list(firstPage);

        assertThat(result.total()).isOne();
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).companyId()).isEqualTo(COMPANY_ID);

        AdminEnterpriseReviewQuery emptyPage = AdminEnterpriseReviewQuery.parse(
                "2",
                "20",
                null,
                null,
                null
        );
        when(mapper.count(emptyPage)).thenReturn(1L);
        assertThat(service.list(emptyPage).items()).isEmpty();
        verify(mapper, never()).findPage(emptyPage);
    }

    @Test
    void returnsDetailWithImmutableHistory() {
        AdminEnterpriseReviewDetailRow row = detail(
                REJECTED,
                ACCOUNT_PENDING,
                2,
                now()
        );
        when(mapper.findByCompanyId(COMPANY_ID)).thenReturn(row);
        when(mapper.findHistory(COMPANY_ID)).thenReturn(List.of(history()));

        AdminEnterpriseReviewDetailView result = service.get(COMPANY_ID);

        assertThat(result.companyId()).isEqualTo(COMPANY_ID);
        assertThat(result.accountId()).isEqualTo(ACCOUNT_ID);
        assertThat(result.reviewHistory()).hasSize(1);
        assertThat(result.reviewHistory().get(0).decision()).isEqualTo(REJECT);
    }

    @Test
    void approvesPendingCompanyAccountAndWritesReviewFact() {
        AdminEnterpriseReviewDetailRow current = detail(
                PENDING_REVIEW,
                ACCOUNT_PENDING,
                3,
                now()
        );
        AdminEnterpriseReviewDetailRow approved = detail(
                APPROVED,
                ACTIVE,
                3,
                now()
        );
        when(mapper.findByCompanyIdForUpdate(COMPANY_ID)).thenReturn(current);
        when(mapper.updateCompanyDecision(COMPANY_ID, 3, APPROVED)).thenReturn(1);
        when(mapper.updateAccountStatus(
                ACCOUNT_ID,
                COMPANY_ID,
                ACCOUNT_PENDING,
                ACTIVE
        )).thenReturn(1);
        when(mapper.insertReviewRecord(
                COMPANY_ID,
                3,
                APPROVED,
                APPROVE,
                null,
                ADMIN_ID,
                TRACE_ID
        )).thenReturn(1);
        when(mapper.findByCompanyId(COMPANY_ID)).thenReturn(approved);
        when(mapper.findHistory(COMPANY_ID)).thenReturn(List.of());

        AdminEnterpriseReviewDetailView result = service.decide(
                ADMIN_ID,
                COMPANY_ID,
                command(APPROVE, null, 3),
                TRACE_ID
        );

        assertThat(result.reviewStatus()).isEqualTo(APPROVED);
        assertThat(result.accountStatus()).isEqualTo(ACTIVE);
        verify(mapper).insertReviewRecord(
                COMPANY_ID,
                3,
                APPROVED,
                APPROVE,
                null,
                ADMIN_ID,
                TRACE_ID
        );
    }

    @Test
    void rejectsPendingCompanyWithoutChangingPendingAccount() {
        AdminEnterpriseReviewDetailRow current = detail(
                PENDING_REVIEW,
                ACCOUNT_PENDING,
                4,
                now()
        );
        AdminEnterpriseReviewDetailRow rejected = detail(
                REJECTED,
                ACCOUNT_PENDING,
                4,
                now()
        );
        when(mapper.findByCompanyIdForUpdate(COMPANY_ID)).thenReturn(current);
        when(mapper.updateCompanyDecision(COMPANY_ID, 4, REJECTED)).thenReturn(1);
        when(mapper.insertReviewRecord(
                COMPANY_ID,
                4,
                REJECTED,
                REJECT,
                "请补充核心业务",
                ADMIN_ID,
                TRACE_ID
        )).thenReturn(1);
        when(mapper.findByCompanyId(COMPANY_ID)).thenReturn(rejected);
        when(mapper.findHistory(COMPANY_ID)).thenReturn(List.of(history()));

        AdminEnterpriseReviewDetailView result = service.decide(
                ADMIN_ID,
                COMPANY_ID,
                command(REJECT, "请补充核心业务", 4),
                TRACE_ID
        );

        assertThat(result.reviewStatus()).isEqualTo(REJECTED);
        verify(mapper, never()).updateAccountStatus(
                anyLong(),
                anyLong(),
                any(EnterpriseAccountStatus.class),
                any(EnterpriseAccountStatus.class)
        );
    }

    @Test
    void rejectsMissingDisabledInconsistentAndNonPendingAggregates() {
        AdminEnterpriseReviewDetailRow missingAccount = new AdminEnterpriseReviewDetailRow(
                COMPANY_ID,
                "示例企业",
                null,
                "互联网",
                "上海",
                null,
                null,
                null,
                3,
                null,
                PENDING_REVIEW,
                0,
                now(),
                now(),
                now(),
                null,
                null,
                null
        );
        when(mapper.findByCompanyIdForUpdate(COMPANY_ID)).thenReturn(
                null,
                missingAccount,
                detail(
                        PENDING_REVIEW,
                        EnterpriseAccountStatus.DISABLED,
                        0,
                        now()
                ),
                detail(PENDING_REVIEW, ACTIVE, 0, now()),
                detail(DRAFT, ACCOUNT_PENDING, 0, null)
        );

        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 0),
                        TRACE_ID
                ),
                "ENTERPRISE_COMPANY_NOT_FOUND"
        );
        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 0),
                        TRACE_ID
                ),
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );
        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 0),
                        TRACE_ID
                ),
                "ENTERPRISE_ACCOUNT_DISABLED"
        );
        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 0),
                        TRACE_ID
                ),
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );
        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 0),
                        TRACE_ID
                ),
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );
    }

    @Test
    void rejectsMissingSubmissionTimestampAndStaleVersion() {
        when(mapper.findByCompanyIdForUpdate(COMPANY_ID)).thenReturn(
                detail(PENDING_REVIEW, ACCOUNT_PENDING, 2, null),
                detail(PENDING_REVIEW, ACCOUNT_PENDING, 2, now())
        );

        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 2),
                        TRACE_ID
                ),
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );
        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 1),
                        TRACE_ID
                ),
                "ENTERPRISE_REVIEW_VERSION_CONFLICT"
        );
    }

    @Test
    void reportsConditionalRaceAndDownstreamWriteFailures() {
        AdminEnterpriseReviewDetailRow pending = detail(
                PENDING_REVIEW,
                ACCOUNT_PENDING,
                2,
                now()
        );
        when(mapper.findByCompanyIdForUpdate(COMPANY_ID)).thenReturn(
                pending,
                pending,
                pending
        );
        when(mapper.updateCompanyDecision(COMPANY_ID, 2, APPROVED))
                .thenReturn(0, 1, 1);
        when(mapper.findByCompanyId(COMPANY_ID)).thenReturn(
                detail(APPROVED, ACTIVE, 2, now())
        );

        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 2),
                        TRACE_ID
                ),
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );

        when(mapper.updateAccountStatus(
                ACCOUNT_ID,
                COMPANY_ID,
                ACCOUNT_PENDING,
                ACTIVE
        )).thenReturn(0, 1);
        assertCode(
                () -> service.decide(
                        ADMIN_ID,
                        COMPANY_ID,
                        command(APPROVE, null, 2),
                        TRACE_ID
                ),
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );

        when(mapper.insertReviewRecord(
                COMPANY_ID,
                2,
                APPROVED,
                APPROVE,
                null,
                ADMIN_ID,
                TRACE_ID
        )).thenReturn(0);
        assertThatThrownBy(() -> service.decide(
                ADMIN_ID,
                COMPANY_ID,
                command(APPROVE, null, 2),
                TRACE_ID
        )).isInstanceOf(IllegalStateException.class);
    }

    private AdminEnterpriseReviewDecisionCommand command(
            EnterpriseReviewDecision decision,
            String reason,
            long version
    ) {
        return new AdminEnterpriseReviewDecisionCommand(
                decision,
                reason,
                version
        );
    }

    private AdminEnterpriseReviewSummaryRow summary() {
        return new AdminEnterpriseReviewSummaryRow(
                COMPANY_ID,
                "示例企业",
                null,
                "互联网",
                "上海",
                PENDING_REVIEW,
                3,
                now(),
                ACCOUNT_ID,
                "enterprise-demo",
                ACCOUNT_PENDING,
                now()
        );
    }

    private AdminEnterpriseReviewDetailRow detail(
            CompanyReviewStatus reviewStatus,
            EnterpriseAccountStatus accountStatus,
            long version,
            LocalDateTime submittedAt
    ) {
        return new AdminEnterpriseReviewDetailRow(
                COMPANY_ID,
                "示例企业",
                null,
                "互联网",
                "上海",
                "演示地址",
                "https://example.test",
                null,
                3,
                "企业简介",
                reviewStatus,
                version,
                submittedAt,
                now(),
                now(),
                ACCOUNT_ID,
                "enterprise-demo",
                accountStatus
        );
    }

    private AdminEnterpriseReviewHistoryRow history() {
        return new AdminEnterpriseReviewHistoryRow(
                22001,
                REJECT,
                "请补充资料",
                1,
                ADMIN_ID,
                TRACE_ID,
                now()
        );
    }

    private LocalDateTime now() {
        return LocalDateTime.of(2026, 7, 27, 12, 0);
    }

    private static void assertCode(Runnable action, String expectedCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo(expectedCode));
    }
}
