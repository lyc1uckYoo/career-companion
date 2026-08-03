package com.careercompanion.recruitment.enterprise.admin.application;

import com.careercompanion.recruitment.enterprise.admin.persistence.AdminEnterpriseReviewDetailRow;
import com.careercompanion.recruitment.enterprise.admin.persistence.AdminEnterpriseReviewHistoryRow;
import com.careercompanion.recruitment.enterprise.admin.persistence.AdminEnterpriseReviewMapper;
import com.careercompanion.recruitment.enterprise.admin.persistence.AdminEnterpriseReviewSummaryRow;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewRuleException;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewStateMachine;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewTransition;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Profile("identity")
public class AdminEnterpriseReviewService {

    private final AdminEnterpriseReviewMapper mapper;

    public AdminEnterpriseReviewService(AdminEnterpriseReviewMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public AdminEnterpriseReviewPageView list(AdminEnterpriseReviewQuery query) {
        long total = mapper.count(query);
        List<AdminEnterpriseReviewSummaryView> items = query.offset() >= total
                ? List.of()
                : mapper.findPage(query).stream().map(this::toSummary).toList();
        return new AdminEnterpriseReviewPageView(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public AdminEnterpriseReviewDetailView get(long companyId) {
        return toDetail(requireCompany(mapper.findByCompanyId(companyId)));
    }

    @Transactional
    public AdminEnterpriseReviewDetailView decide(
            long reviewerPrincipalId,
            long companyId,
            AdminEnterpriseReviewDecisionCommand command,
            String traceId
    ) {
        requireInternalDecisionContext(reviewerPrincipalId, traceId);
        AdminEnterpriseReviewDetailRow current = requireCompany(
                mapper.findByCompanyIdForUpdate(companyId)
        );
        requireAccount(current);

        EnterpriseReviewTransition transition = translateRules(() ->
                EnterpriseReviewStateMachine.decide(
                        current.reviewStatus(),
                        current.accountStatus(),
                        command.decision()
                )
        );
        if (current.submittedAt() == null) {
            throw AdminEnterpriseReviewException.stateConflict();
        }
        if (current.profileVersion() != command.profileVersion()) {
            throw AdminEnterpriseReviewException.versionConflict();
        }
        if (mapper.updateCompanyDecision(
                companyId,
                command.profileVersion(),
                transition.companyStatus()
        ) != 1) {
            throw translateDecisionRace(companyId, command.profileVersion());
        }
        updateAccountIfRequired(current, transition);
        if (mapper.insertReviewRecord(
                companyId,
                command.profileVersion(),
                transition.companyStatus(),
                command.decision(),
                command.reason(),
                reviewerPrincipalId,
                traceId
        ) != 1) {
            throw new IllegalStateException(
                    "Enterprise review record insert did not affect one row"
            );
        }
        return toDetail(requireCompany(mapper.findByCompanyId(companyId)));
    }

    private void updateAccountIfRequired(
            AdminEnterpriseReviewDetailRow current,
            EnterpriseReviewTransition transition
    ) {
        if (transition.accountStatus() == current.accountStatus()) {
            return;
        }
        if (mapper.updateAccountStatus(
                current.accountId(),
                current.companyId(),
                current.accountStatus(),
                transition.accountStatus()
        ) != 1) {
            throw AdminEnterpriseReviewException.stateConflict();
        }
    }

    private AdminEnterpriseReviewDetailRow requireCompany(
            AdminEnterpriseReviewDetailRow row
    ) {
        if (row == null) {
            throw AdminEnterpriseReviewException.companyNotFound();
        }
        return row;
    }

    private void requireAccount(AdminEnterpriseReviewDetailRow row) {
        if (!row.hasAccount()) {
            throw AdminEnterpriseReviewException.stateConflict();
        }
    }

    private void requireInternalDecisionContext(
            long reviewerPrincipalId,
            String traceId
    ) {
        if (reviewerPrincipalId <= 0
                || traceId == null
                || traceId.isBlank()
                || traceId.length() > 64) {
            throw new IllegalArgumentException(
                    "Enterprise review internal decision context is invalid"
            );
        }
    }

    private AdminEnterpriseReviewException translateDecisionRace(
            long companyId,
            long expectedVersion
    ) {
        AdminEnterpriseReviewDetailRow latest = mapper.findByCompanyId(companyId);
        if (latest == null) {
            return AdminEnterpriseReviewException.companyNotFound();
        }
        if (latest.profileVersion() != expectedVersion) {
            return AdminEnterpriseReviewException.versionConflict();
        }
        return AdminEnterpriseReviewException.stateConflict();
    }

    private EnterpriseReviewTransition translateRules(ReviewRule rule) {
        try {
            return rule.apply();
        } catch (EnterpriseReviewRuleException exception) {
            throw switch (exception.violation()) {
                case ACCOUNT_DISABLED ->
                        AdminEnterpriseReviewException.accountDisabled();
                case ACCOUNT_STATE_CONFLICT, REVIEW_IN_PROGRESS,
                     PROFILE_CHANGE_REQUIRED, PROFILE_VERSION_INVALID,
                     REVIEW_STATE_CONFLICT, DECISION_REQUIRED ->
                        AdminEnterpriseReviewException.stateConflict();
            };
        }
    }

    private AdminEnterpriseReviewSummaryView toSummary(
            AdminEnterpriseReviewSummaryRow row
    ) {
        return new AdminEnterpriseReviewSummaryView(
                row.companyId(),
                row.companyName(),
                row.logoUrl(),
                row.industry(),
                row.city(),
                row.reviewStatus(),
                row.profileVersion(),
                row.submittedAt(),
                row.accountId(),
                row.username(),
                row.accountStatus(),
                row.updatedAt()
        );
    }

    private AdminEnterpriseReviewDetailView toDetail(
            AdminEnterpriseReviewDetailRow row
    ) {
        requireAccount(row);
        return new AdminEnterpriseReviewDetailView(
                row.companyId(),
                row.name(),
                row.logoUrl(),
                row.industry(),
                row.city(),
                row.address(),
                row.websiteUrl(),
                row.recruitmentUrl(),
                row.scaleCode(),
                row.description(),
                row.reviewStatus(),
                row.profileVersion(),
                row.submittedAt(),
                row.createdAt(),
                row.updatedAt(),
                row.accountId(),
                row.username(),
                row.accountStatus(),
                mapper.findHistory(row.companyId()).stream()
                        .map(this::toHistory)
                        .toList()
        );
    }

    private AdminEnterpriseReviewHistoryView toHistory(
            AdminEnterpriseReviewHistoryRow row
    ) {
        return new AdminEnterpriseReviewHistoryView(
                row.decision(),
                row.reason(),
                row.submittedProfileVersion(),
                row.reviewerPrincipalId(),
                row.traceId(),
                row.reviewedAt()
        );
    }

    @FunctionalInterface
    private interface ReviewRule {
        EnterpriseReviewTransition apply();
    }
}
