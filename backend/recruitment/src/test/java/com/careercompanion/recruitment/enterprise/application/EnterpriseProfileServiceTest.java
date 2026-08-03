package com.careercompanion.recruitment.enterprise.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.enterprise.persistence.EnterpriseProfileMapper;
import com.careercompanion.recruitment.enterprise.persistence.EnterpriseProfileRow;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.APPROVED;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.DRAFT;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.PENDING_REVIEW;
import static com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus.REJECTED;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus.ACTIVE;
import static com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus.DISABLED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EnterpriseProfileServiceTest {

    private static final long ENTERPRISE_ID = 2001L;
    private static final long COMPANY_ID = 21001L;
    private static final EnterpriseAccountStatus ACCOUNT_PENDING =
            EnterpriseAccountStatus.PENDING_REVIEW;

    private final EnterpriseProfileMapper mapper = mock(EnterpriseProfileMapper.class);
    private final EnterpriseProfileService service = new EnterpriseProfileService(mapper);

    @Test
    void returnsOwnedCompanyAndRejectsMissingOwnership() {
        when(mapper.findByEnterpriseId(ENTERPRISE_ID))
                .thenReturn(row(DRAFT, ACCOUNT_PENDING, 0, null));

        EnterpriseProfileView view = service.get(ENTERPRISE_ID);

        assertThat(view.companyId()).isEqualTo(COMPANY_ID);
        assertThat(view.reviewStatus()).isEqualTo(DRAFT);
        assertThat(view.version()).isZero();

        when(mapper.findByEnterpriseId(ENTERPRISE_ID))
                .thenReturn(rowWithBrokenLink());
        assertCode(
                () -> service.get(ENTERPRISE_ID),
                "ENTERPRISE_COMPANY_LINK_MISSING"
        );
    }

    @Test
    void normalizedNoOpKeepsVersionAndApprovedState() {
        EnterpriseProfileRow current = row(APPROVED, ACTIVE, 3, null);
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID)).thenReturn(current);

        EnterpriseProfileView view = service.update(
                ENTERPRISE_ID,
                command(3, "  示例企业  ", "  ")
        );

        assertThat(view.version()).isEqualTo(3);
        assertThat(view.reviewStatus()).isEqualTo(APPROVED);
        verify(mapper, never()).updateCompanyProfile(
                anyLong(),
                anyLong(),
                any(CompanyReviewStatus.class),
                any(CompanyReviewStatus.class),
                any(EnterpriseProfileCommand.class)
        );
        verify(mapper, never()).updateAccountStatus(
                anyLong(),
                anyLong(),
                any(EnterpriseAccountStatus.class),
                any(EnterpriseAccountStatus.class)
        );
    }

    @Test
    void updatesDraftAfterNormalizationWithoutChangingAccountStatus() {
        EnterpriseProfileRow current = row(DRAFT, ACCOUNT_PENDING, 0, null);
        EnterpriseProfileRow updated = row(DRAFT, ACCOUNT_PENDING, 1, null);
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID)).thenReturn(current);
        when(mapper.updateCompanyProfile(
                COMPANY_ID,
                0,
                DRAFT,
                DRAFT,
                command(0, "新示例企业", null)
        )).thenReturn(1);
        when(mapper.findByEnterpriseId(ENTERPRISE_ID)).thenReturn(updated);

        EnterpriseProfileView view = service.update(
                ENTERPRISE_ID,
                command(0, "  新示例企业  ", " ")
        );

        assertThat(view.version()).isEqualTo(1);
        verify(mapper, never()).updateAccountStatus(
                anyLong(),
                anyLong(),
                any(EnterpriseAccountStatus.class),
                any(EnterpriseAccountStatus.class)
        );
    }

    @Test
    void approvedChangeAtomicallyReturnsToDraftAndRevokesActiveStatus() {
        EnterpriseProfileRow current = row(APPROVED, ACTIVE, 2, null);
        EnterpriseProfileRow updated = row(DRAFT, ACCOUNT_PENDING, 3, null);
        EnterpriseProfileCommand command = command(2, "审核后改名企业", null);
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID)).thenReturn(current);
        when(mapper.updateCompanyProfile(
                COMPANY_ID,
                2,
                APPROVED,
                DRAFT,
                command
        )).thenReturn(1);
        when(mapper.updateAccountStatus(
                ENTERPRISE_ID,
                COMPANY_ID,
                ACTIVE,
                ACCOUNT_PENDING
        )).thenReturn(1);
        when(mapper.findByEnterpriseId(ENTERPRISE_ID)).thenReturn(updated);

        EnterpriseProfileView view = service.update(ENTERPRISE_ID, command);

        assertThat(view.reviewStatus()).isEqualTo(DRAFT);
        assertThat(view.version()).isEqualTo(3);
        verify(mapper).updateAccountStatus(
                ENTERPRISE_ID,
                COMPANY_ID,
                ACTIVE,
                ACCOUNT_PENDING
        );
    }

    @Test
    void rejectsStalePendingDisabledAndExternalLogoUpdates() {
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID))
                .thenReturn(
                        row(DRAFT, ACCOUNT_PENDING, 2, null),
                        row(PENDING_REVIEW, ACCOUNT_PENDING, 2, null),
                        row(DRAFT, DISABLED, 2, null),
                        row(DRAFT, ACCOUNT_PENDING, 2, null)
                );

        assertCode(
                () -> service.update(
                        ENTERPRISE_ID,
                        command(1, "过期企业", null)
                ),
                "ENTERPRISE_PROFILE_VERSION_CONFLICT"
        );
        assertCode(
                () -> service.update(
                        ENTERPRISE_ID,
                        command(2, "待审改名企业", null)
                ),
                "ENTERPRISE_REVIEW_IN_PROGRESS"
        );
        assertCode(
                () -> service.update(
                        ENTERPRISE_ID,
                        command(2, "禁用企业", null)
                ),
                "ENTERPRISE_ACCOUNT_DISABLED"
        );
        assertCode(
                () -> service.update(
                        ENTERPRISE_ID,
                        command(2, "外链企业", "https://untrusted.example.test/logo.png")
                ),
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
    }

    @Test
    void rejectsPendingUpdateEvenWhenThePayloadIsANormalizedNoOp() {
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID))
                .thenReturn(row(PENDING_REVIEW, ACCOUNT_PENDING, 2, null));

        assertCode(
                () -> service.update(
                        ENTERPRISE_ID,
                        command(2, "示例企业", null)
                ),
                "ENTERPRISE_REVIEW_IN_PROGRESS"
        );
    }

    @Test
    void preservesOnlyTheExactHistoricalHttpsLogoOrControlledLocator() {
        EnterpriseProfileRow historical = row(
                DRAFT,
                ACCOUNT_PENDING,
                0,
                null,
                "https://legacy.example.test/logo.png"
        );
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID))
                .thenReturn(historical, historical);
        when(mapper.updateCompanyProfile(
                COMPANY_ID,
                0,
                DRAFT,
                DRAFT,
                command(0, "历史企业新名称", "https://legacy.example.test/logo.png")
        )).thenReturn(1);
        when(mapper.findByEnterpriseId(ENTERPRISE_ID))
                .thenReturn(row(DRAFT, ACCOUNT_PENDING, 1, null));

        service.update(
                ENTERPRISE_ID,
                command(0, "历史企业新名称", "https://legacy.example.test/logo.png")
        );

        assertCode(
                () -> service.update(
                        ENTERPRISE_ID,
                        command(0, "历史企业新名称", "https://other.example.test/logo.png")
                ),
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
    }

    @Test
    void submitsCompleteDraftWithoutIncrementingProfileVersion() {
        EnterpriseProfileRow current = row(DRAFT, ACCOUNT_PENDING, 4, null);
        EnterpriseProfileRow submitted = row(PENDING_REVIEW, ACCOUNT_PENDING, 4, null);
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID)).thenReturn(current);
        when(mapper.submitReview(COMPANY_ID, 4, DRAFT)).thenReturn(1);
        when(mapper.findByEnterpriseId(ENTERPRISE_ID)).thenReturn(submitted);

        EnterpriseProfileView view = service.submit(ENTERPRISE_ID, 4);

        assertThat(view.reviewStatus()).isEqualTo(PENDING_REVIEW);
        assertThat(view.version()).isEqualTo(4);
    }

    @Test
    void rejectsIncompleteRepeatedApprovedAndStaleSubmissions() {
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID))
                .thenReturn(
                        incompleteRow(),
                        row(PENDING_REVIEW, ACCOUNT_PENDING, 1, null),
                        row(APPROVED, ACTIVE, 1, null),
                        row(DRAFT, ACCOUNT_PENDING, 2, null)
                );

        assertCode(
                () -> service.submit(ENTERPRISE_ID, 0),
                "ENTERPRISE_REVIEW_PROFILE_INCOMPLETE"
        );
        assertCode(
                () -> service.submit(ENTERPRISE_ID, 1),
                "ENTERPRISE_REVIEW_IN_PROGRESS"
        );
        assertCode(
                () -> service.submit(ENTERPRISE_ID, 1),
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );
        assertCode(
                () -> service.submit(ENTERPRISE_ID, 1),
                "ENTERPRISE_REVIEW_VERSION_CONFLICT"
        );
    }

    @Test
    void rejectedProfileRequiresVersionGreaterThanLatestDecisionVersion() {
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID))
                .thenReturn(
                        row(REJECTED, ACCOUNT_PENDING, 5, 5L),
                        row(REJECTED, ACCOUNT_PENDING, 6, 5L)
                );
        when(mapper.submitReview(COMPANY_ID, 6, REJECTED)).thenReturn(1);
        when(mapper.findByEnterpriseId(ENTERPRISE_ID))
                .thenReturn(row(PENDING_REVIEW, ACCOUNT_PENDING, 6, 5L));

        assertCode(
                () -> service.submit(ENTERPRISE_ID, 5),
                "ENTERPRISE_REVIEW_CHANGE_REQUIRED"
        );
        assertThat(service.submit(ENTERPRISE_ID, 6).reviewStatus())
                .isEqualTo(PENDING_REVIEW);
    }

    @Test
    void reportsConditionalRacesAndAccountUpdateFailureWithoutSuccess() {
        EnterpriseProfileCommand draftCommand = command(2, "并发企业", null);
        when(mapper.findByEnterpriseIdForUpdate(ENTERPRISE_ID))
                .thenReturn(
                        row(DRAFT, ACCOUNT_PENDING, 2, null),
                        row(APPROVED, ACTIVE, 2, null)
                );
        when(mapper.updateCompanyProfile(
                COMPANY_ID,
                2,
                DRAFT,
                DRAFT,
                draftCommand
        )).thenReturn(0);
        when(mapper.findByEnterpriseId(ENTERPRISE_ID))
                .thenReturn(row(DRAFT, ACCOUNT_PENDING, 3, null));

        assertCode(
                () -> service.update(ENTERPRISE_ID, draftCommand),
                "ENTERPRISE_PROFILE_VERSION_CONFLICT"
        );

        EnterpriseProfileCommand approvedCommand =
                command(2, "账号竞争企业", null);
        when(mapper.updateCompanyProfile(
                COMPANY_ID,
                2,
                APPROVED,
                DRAFT,
                approvedCommand
        )).thenReturn(1);
        when(mapper.updateAccountStatus(
                ENTERPRISE_ID,
                COMPANY_ID,
                ACTIVE,
                ACCOUNT_PENDING
        )).thenReturn(0);

        assertCode(
                () -> service.update(ENTERPRISE_ID, approvedCommand),
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );
    }

    private EnterpriseProfileCommand command(
            long version,
            String name,
            String logoUrl
    ) {
        return new EnterpriseProfileCommand(
                name,
                logoUrl,
                "互联网",
                "上海",
                null,
                "https://example.test",
                null,
                3,
                "企业介绍",
                version
        );
    }

    private EnterpriseProfileRow row(
            CompanyReviewStatus reviewStatus,
            EnterpriseAccountStatus accountStatus,
            long version,
            Long reviewedVersion
    ) {
        return row(reviewStatus, accountStatus, version, reviewedVersion, null);
    }

    private EnterpriseProfileRow row(
            CompanyReviewStatus reviewStatus,
            EnterpriseAccountStatus accountStatus,
            long version,
            Long reviewedVersion,
            String logoUrl
    ) {
        LocalDateTime now = LocalDateTime.of(2026, 7, 27, 12, 0);
        return new EnterpriseProfileRow(
                ENTERPRISE_ID,
                COMPANY_ID,
                accountStatus,
                COMPANY_ID,
                "示例企业",
                logoUrl,
                "互联网",
                "上海",
                null,
                "https://example.test",
                null,
                3,
                "企业介绍",
                reviewStatus,
                version,
                reviewStatus == DRAFT ? null : now,
                reviewedVersion,
                reviewedVersion == null ? null : "最近审核理由",
                reviewedVersion == null ? null : now,
                now,
                now
        );
    }

    private EnterpriseProfileRow incompleteRow() {
        EnterpriseProfileRow base = row(DRAFT, ACCOUNT_PENDING, 0, null);
        return new EnterpriseProfileRow(
                base.enterpriseId(),
                base.linkedCompanyId(),
                base.accountStatus(),
                base.companyId(),
                base.name(),
                base.logoUrl(),
                null,
                base.city(),
                base.address(),
                base.websiteUrl(),
                base.recruitmentUrl(),
                base.scaleCode(),
                base.description(),
                base.reviewStatus(),
                base.profileVersion(),
                base.submittedAt(),
                base.lastReviewedProfileVersion(),
                base.lastReviewReason(),
                base.lastReviewedAt(),
                base.createdAt(),
                base.updatedAt()
        );
    }

    private EnterpriseProfileRow rowWithBrokenLink() {
        EnterpriseProfileRow base = row(DRAFT, ACCOUNT_PENDING, 0, null);
        return new EnterpriseProfileRow(
                base.enterpriseId(),
                COMPANY_ID,
                base.accountStatus(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    private static void assertCode(Runnable action, String expectedCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo(expectedCode));
    }
}
