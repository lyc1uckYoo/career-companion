package com.careercompanion.recruitment.job.admin.application;

import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.job.admin.persistence.AdminJobReviewEventRow;
import com.careercompanion.recruitment.job.admin.persistence.AdminJobReviewMapper;
import com.careercompanion.recruitment.job.admin.persistence.AdminJobReviewRow;
import com.careercompanion.recruitment.job.admin.persistence.AdminJobReviewSummaryRow;
import com.careercompanion.recruitment.job.domain.JobContent;
import com.careercompanion.recruitment.job.domain.JobRuleException;
import com.careercompanion.recruitment.job.domain.JobState;
import com.careercompanion.recruitment.job.domain.JobStateMachine;
import com.careercompanion.recruitment.job.domain.JobTag;
import com.careercompanion.recruitment.job.domain.JobTransition;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobTagRow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
@Profile("identity")
public class AdminJobReviewService {

    private final AdminJobReviewMapper mapper;
    private final Clock clock;

    @Autowired
    public AdminJobReviewService(AdminJobReviewMapper mapper) {
        this(mapper, Clock.systemUTC());
    }

    AdminJobReviewService(AdminJobReviewMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AdminJobReviewPageView list(AdminJobReviewQuery query) {
        Objects.requireNonNull(query, "query");
        long total = mapper.count(query);
        List<AdminJobReviewSummaryView> items = query.offset() >= total
                ? List.of()
                : mapper.findPage(query).stream().map(this::toSummary).toList();
        return new AdminJobReviewPageView(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public AdminJobReviewDetailView get(long jobId) {
        requirePositiveJobId(jobId);
        return detail(requireJob(mapper.findById(jobId)));
    }

    @Transactional
    public AdminJobReviewDetailView decide(
            long reviewerPrincipalId,
            long jobId,
            AdminJobReviewDecisionCommand command,
            String traceId
    ) {
        requireInternalContext(reviewerPrincipalId, traceId);
        requirePositiveJobId(jobId);
        Objects.requireNonNull(command, "command");
        AdminJobReviewRow current = requireJob(mapper.findByIdForUpdate(jobId));
        requireQualified(current);
        Instant now = clock.instant();
        JobState state = toState(current, mapper.findTags(jobId));
        JobTransition transition = translate(() ->
                command.decision() == AdminJobReviewDecision.APPROVE
                        ? JobStateMachine.approve(
                                state,
                                command.version(),
                                command.submittedContentVersion(),
                                command.reason(),
                                current.companyReviewStatus(),
                                current.accountStatus(),
                                now
                        )
                        : JobStateMachine.reject(
                                state,
                                command.version(),
                                command.submittedContentVersion(),
                                command.reason(),
                                current.companyReviewStatus(),
                                current.accountStatus()
                        )
        );
        if (mapper.updateDecision(
                jobId,
                command.version(),
                command.submittedContentVersion(),
                transition.after().lifecycleStatus(),
                transition.after().version(),
                transition.after().approvedContentVersion(),
                transition.after().publishedAt(),
                transition.after().offlineAt()
        ) != 1) {
            throw translateDecisionRace(jobId, command);
        }
        if (mapper.insertEvent(
                jobId,
                transition.eventType(),
                transition.before().lifecycleStatus(),
                transition.after().lifecycleStatus(),
                transition.before().version(),
                transition.after().version(),
                transition.after().contentVersion(),
                transition.reason(),
                PrincipalType.ADMIN,
                reviewerPrincipalId,
                traceId,
                now
        ) != 1) {
            throw new IllegalStateException(
                    "Job review event insert did not affect one row"
            );
        }
        return detail(requireJob(mapper.findById(jobId)));
    }

    private AdminJobReviewException translateDecisionRace(
            long jobId,
            AdminJobReviewDecisionCommand command
    ) {
        AdminJobReviewRow latest = mapper.findById(jobId);
        if (latest == null) {
            return AdminJobReviewException.notFound();
        }
        if (latest.companyReviewStatus() != CompanyReviewStatus.APPROVED) {
            return AdminJobReviewException.companyNotApproved();
        }
        if (latest.accountStatus() != EnterpriseAccountStatus.ACTIVE) {
            return AdminJobReviewException.enterpriseAccountInactive();
        }
        if (latest.version() != command.version()) {
            return AdminJobReviewException.versionConflict();
        }
        if (latest.submittedContentVersion() == null
                || latest.submittedContentVersion()
                != command.submittedContentVersion()
                || latest.contentVersion()
                != command.submittedContentVersion()) {
            return AdminJobReviewException.reviewVersionConflict();
        }
        return AdminJobReviewException.stateConflict();
    }

    private void requireQualified(AdminJobReviewRow row) {
        if (row.companyReviewStatus() != CompanyReviewStatus.APPROVED) {
            throw AdminJobReviewException.companyNotApproved();
        }
        if (row.enterpriseAccountId() == null
                || row.accountStatus() != EnterpriseAccountStatus.ACTIVE) {
            throw AdminJobReviewException.enterpriseAccountInactive();
        }
    }

    private AdminJobReviewRow requireJob(AdminJobReviewRow row) {
        if (row == null) {
            throw AdminJobReviewException.notFound();
        }
        return row;
    }

    private AdminJobReviewSummaryView toSummary(
            AdminJobReviewSummaryRow row
    ) {
        return new AdminJobReviewSummaryView(
                row.jobId(),
                row.title(),
                row.companyId(),
                row.companyName(),
                row.enterpriseAccountId(),
                row.username(),
                row.accountStatus(),
                row.employmentType(),
                row.city(),
                row.urgent(),
                row.lifecycleStatus(),
                row.version(),
                row.contentVersion(),
                row.submittedContentVersion(),
                row.submittedAt(),
                row.publishedAt(),
                row.expiresAt(),
                row.updatedAt()
        );
    }

    private AdminJobReviewDetailView detail(AdminJobReviewRow row) {
        List<EnterpriseJobTagRow> tags = mapper.findTags(row.jobId());
        return new AdminJobReviewDetailView(
                row.jobId(),
                row.companyId(),
                row.companyName(),
                row.companyReviewStatus(),
                row.enterpriseAccountId(),
                row.username(),
                row.accountStatus(),
                row.title(),
                row.employmentType(),
                row.city(),
                row.address(),
                row.salaryMin(),
                row.salaryMax(),
                row.salaryDescription(),
                row.experienceLevel(),
                row.educationLevel(),
                row.majorRequirement(),
                row.description(),
                row.requirements(),
                row.responsibilities(),
                row.urgent(),
                row.expiresAt(),
                tags.stream().map(EnterpriseJobTagRow::displayValue).toList(),
                row.lifecycleStatus(),
                row.version(),
                row.contentVersion(),
                row.submittedContentVersion(),
                row.approvedContentVersion(),
                row.submittedAt(),
                row.publishedAt(),
                row.offlineAt(),
                row.createdAt(),
                row.updatedAt(),
                mapper.findRecentEvents(row.jobId()).stream()
                        .map(this::toEvent)
                        .toList()
        );
    }

    private AdminJobReviewEventView toEvent(AdminJobReviewEventRow row) {
        return new AdminJobReviewEventView(
                row.eventId(),
                row.eventType(),
                row.beforeStatus(),
                row.afterStatus(),
                row.jobVersionBefore(),
                row.jobVersionAfter(),
                row.contentVersion(),
                row.reason(),
                row.operatorPrincipalType(),
                row.operatorPrincipalId(),
                row.traceId(),
                row.occurredAt()
        );
    }

    private JobState toState(
            AdminJobReviewRow row,
            List<EnterpriseJobTagRow> tags
    ) {
        JobContent content = new JobContent(
                row.title(),
                row.employmentType(),
                row.city(),
                row.address(),
                row.salaryMin(),
                row.salaryMax(),
                row.salaryDescription(),
                row.experienceLevel(),
                row.educationLevel(),
                row.majorRequirement(),
                row.description(),
                row.requirements(),
                row.responsibilities(),
                row.urgent(),
                row.expiresAt(),
                tags.stream().map(tag -> new JobTag(
                        tag.normalizedValue(),
                        tag.displayValue(),
                        tag.sortOrder()
                )).toList()
        );
        return new JobState(
                row.lifecycleStatus(),
                row.version(),
                row.contentVersion(),
                row.submittedContentVersion(),
                row.approvedContentVersion(),
                row.submittedAt(),
                row.publishedAt(),
                row.offlineAt(),
                content
        );
    }

    private <T> T translate(JobRule<T> rule) {
        try {
            return rule.apply();
        } catch (JobRuleException exception) {
            throw switch (exception.violation()) {
                case REVIEW_REASON_REQUIRED ->
                        AdminJobReviewException.reasonRequired();
                case EXPIRATION_INVALID ->
                        AdminJobReviewException.reviewExpirationConflict();
                case VERSION_CONFLICT ->
                        AdminJobReviewException.versionConflict();
                case STATE_CONFLICT ->
                        AdminJobReviewException.stateConflict();
                case REVIEW_VERSION_CONFLICT ->
                        AdminJobReviewException.reviewVersionConflict();
                case COMPANY_NOT_APPROVED ->
                        AdminJobReviewException.companyNotApproved();
                case ENTERPRISE_ACCOUNT_INACTIVE ->
                        AdminJobReviewException.enterpriseAccountInactive();
                case CONTENT_INVALID, CONTENT_INCOMPLETE, TAG_INVALID,
                     TAG_LIMIT_EXCEEDED, REVIEW_CHANGE_REQUIRED,
                     APPROVED_CONTENT_REQUIRED, STATE_SNAPSHOT_INVALID ->
                        AdminJobReviewException.validationFailed();
            };
        } catch (NullPointerException exception) {
            throw AdminJobReviewException.validationFailed();
        }
    }

    private static void requireInternalContext(
            long reviewerPrincipalId,
            String traceId
    ) {
        if (reviewerPrincipalId <= 0
                || traceId == null
                || traceId.isBlank()
                || traceId.length() > 64) {
            throw new IllegalArgumentException(
                    "Job review internal context is invalid"
            );
        }
    }

    private static void requirePositiveJobId(long jobId) {
        if (jobId <= 0) {
            throw AdminJobReviewException.notFound();
        }
    }

    @FunctionalInterface
    private interface JobRule<T> {
        T apply();
    }
}
