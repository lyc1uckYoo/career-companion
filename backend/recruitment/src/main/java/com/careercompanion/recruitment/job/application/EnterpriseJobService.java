package com.careercompanion.recruitment.job.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.job.domain.JobContent;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;
import com.careercompanion.recruitment.job.domain.JobRuleException;
import com.careercompanion.recruitment.job.domain.JobState;
import com.careercompanion.recruitment.job.domain.JobStateMachine;
import com.careercompanion.recruitment.job.domain.JobTag;
import com.careercompanion.recruitment.job.domain.JobTransition;
import com.careercompanion.recruitment.job.domain.JobVisibilityPolicy;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobContextRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobEventRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobEventWriteRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobInsertRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobMapper;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobTagRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobWriteRow;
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
public class EnterpriseJobService {

    private final EnterpriseJobMapper mapper;
    private final Clock clock;

    @Autowired
    public EnterpriseJobService(EnterpriseJobMapper mapper) {
        this(mapper, Clock.systemUTC());
    }

    EnterpriseJobService(EnterpriseJobMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public EnterpriseJobPageView list(
            long enterpriseId,
            EnterpriseJobQuery query
    ) {
        Objects.requireNonNull(query, "query");
        EnterpriseJobContextRow context =
                requireQualifiedContext(enterpriseId, false);
        List<EnterpriseJobSummaryView> items = mapper.listOwnedJobs(
                context.companyId(),
                query
        ).stream().map(row -> toSummary(row, context)).toList();
        long total = mapper.countOwnedJobs(context.companyId(), query);
        return new EnterpriseJobPageView(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public EnterpriseJobStatsView stats(long enterpriseId) {
        EnterpriseJobContextRow context =
                requireQualifiedContext(enterpriseId, false);
        EnterpriseJobMapper.JobStatsRow row = mapper.stats(context.companyId());
        return new EnterpriseJobStatsView(
                row.total(),
                row.publishing(),
                row.draft(),
                row.offline(),
                row.pendingReview(),
                row.rejected()
        );
    }

    @Transactional(readOnly = true)
    public EnterpriseJobDetailView get(long enterpriseId, long jobId) {
        requirePositiveJobId(jobId);
        EnterpriseJobContextRow context =
                requireQualifiedContext(enterpriseId, false);
        return detail(context, requireOwned(context.companyId(), jobId));
    }

    @Transactional
    public EnterpriseJobDetailView create(
            long enterpriseId,
            EnterpriseJobContentCommand command,
            String traceId
    ) {
        validateTrace(traceId);
        EnterpriseJobContextRow context =
                requireQualifiedContext(enterpriseId, true);
        Instant now = clock.instant();
        JobContent content = content(command);
        JobTransition transition = translate(() ->
                JobStateMachine.create(
                        content,
                        context.companyReviewStatus(),
                        context.accountStatus(),
                        now
                )
        );
        EnterpriseJobInsertRow insert = new EnterpriseJobInsertRow(
                context.companyId(),
                content,
                transition.after(),
                content.expiresAt()
        );
        if (mapper.insertJob(insert) != 1 || insert.getId() == null) {
            throw EnterpriseJobException.stateConflict();
        }
        replaceTags(insert.getId(), content.tags());
        insertEvent(
                insert.getId(),
                enterpriseId,
                transition,
                traceId,
                now
        );
        return detail(
                context,
                requireOwned(context.companyId(), insert.getId())
        );
    }

    @Transactional
    public EnterpriseJobDetailView update(
            long enterpriseId,
            long jobId,
            long expectedVersion,
            EnterpriseJobContentCommand command,
            String traceId
    ) {
        validateTrace(traceId);
        requirePositiveJobId(jobId);
        EnterpriseJobContextRow context =
                requireQualifiedContext(enterpriseId, true);
        EnterpriseJobRow row = requireOwnedForUpdate(context.companyId(), jobId);
        JobState current = toState(row, mapper.findTags(jobId));
        Instant now = clock.instant();
        JobTransition transition = translate(() ->
                JobStateMachine.updateContent(
                        current,
                        expectedVersion,
                        content(command),
                        context.companyReviewStatus(),
                        context.accountStatus(),
                        now
                )
        );
        if (!transition.changed()) {
            return detail(context, row);
        }
        persistTransition(
                context,
                enterpriseId,
                row,
                transition,
                traceId,
                now,
                true
        );
        return detail(context, requireOwned(context.companyId(), jobId));
    }

    @Transactional
    public EnterpriseJobDetailView submit(
            long enterpriseId,
            long jobId,
            long expectedVersion,
            String traceId
    ) {
        return transitionOwned(
                enterpriseId,
                jobId,
                traceId,
                (current, context, now) -> JobStateMachine.submitReview(
                        current,
                        expectedVersion,
                        context.companyReviewStatus(),
                        context.accountStatus(),
                        now
                )
        );
    }

    @Transactional
    public EnterpriseJobDetailView offline(
            long enterpriseId,
            long jobId,
            long expectedVersion,
            String reason,
            String traceId
    ) {
        return transitionOwned(
                enterpriseId,
                jobId,
                traceId,
                (current, context, now) -> JobStateMachine.offline(
                        current,
                        expectedVersion,
                        reason,
                        context.companyReviewStatus(),
                        context.accountStatus(),
                        now
                )
        );
    }

    @Transactional
    public EnterpriseJobDetailView republish(
            long enterpriseId,
            long jobId,
            long expectedVersion,
            Instant expiresAt,
            String traceId
    ) {
        return transitionOwned(
                enterpriseId,
                jobId,
                traceId,
                (current, context, now) -> {
                    if (current.lifecycleStatus() == JobLifecycleStatus.OFFLINE) {
                        return JobStateMachine.republish(
                                current,
                                expectedVersion,
                                expiresAt,
                                context.companyReviewStatus(),
                                context.accountStatus(),
                                now
                        );
                    }
                    return JobStateMachine.renew(
                            current,
                            expectedVersion,
                            expiresAt,
                            context.companyReviewStatus(),
                            context.accountStatus(),
                            now
                    );
                }
        );
    }

    @Transactional
    public void deleteDraft(long enterpriseId, long jobId,
                            long expectedVersion, String traceId) {
        validateTrace(traceId);
        requirePositiveJobId(jobId);
        EnterpriseJobContextRow context =
                requireQualifiedContext(enterpriseId, true);
        EnterpriseJobRow row =
                requireOwnedForUpdate(context.companyId(), jobId);
        if (row.version() != expectedVersion) {
            throw EnterpriseJobException.versionConflict();
        }
        if (row.lifecycleStatus() != JobLifecycleStatus.DRAFT) {
            throw EnterpriseJobException.stateConflict();
        }
        if (mapper.archiveDraft(context.companyId(), jobId, expectedVersion,
                enterpriseId, clock.instant()) != 1) {
            throw EnterpriseJobException.versionConflict();
        }
    }

    private EnterpriseJobDetailView transitionOwned(
            long enterpriseId,
            long jobId,
            String traceId,
            TransitionOperation operation
    ) {
        validateTrace(traceId);
        requirePositiveJobId(jobId);
        EnterpriseJobContextRow context =
                requireQualifiedContext(enterpriseId, true);
        EnterpriseJobRow row = requireOwnedForUpdate(context.companyId(), jobId);
        JobState current = toState(row, mapper.findTags(jobId));
        Instant now = clock.instant();
        JobTransition transition = translate(() ->
                operation.apply(current, context, now)
        );
        persistTransition(
                context,
                enterpriseId,
                row,
                transition,
                traceId,
                now,
                false
        );
        return detail(context, requireOwned(context.companyId(), jobId));
    }

    private void persistTransition(
            EnterpriseJobContextRow context,
            long enterpriseId,
            EnterpriseJobRow currentRow,
            JobTransition transition,
            String traceId,
            Instant now,
            boolean replaceTags
    ) {
        EnterpriseJobWriteRow write = new EnterpriseJobWriteRow(
                currentRow.jobId(),
                context.companyId(),
                currentRow.version(),
                currentRow.lifecycleStatus(),
                transition.after().content(),
                transition.after(),
                transition.after().submittedAt(),
                transition.after().publishedAt(),
                transition.after().offlineAt(),
                transition.after().content().expiresAt()
        );
        if (mapper.updateJob(write) != 1) {
            throw EnterpriseJobException.versionConflict();
        }
        if (replaceTags) {
            replaceTags(currentRow.jobId(), transition.after().content().tags());
        }
        insertEvent(
                currentRow.jobId(),
                enterpriseId,
                transition,
                traceId,
                now
        );
    }

    private void replaceTags(long jobId, List<JobTag> tags) {
        mapper.deleteTags(jobId);
        if (!tags.isEmpty()) {
            mapper.insertTags(
                    jobId,
                    tags.stream().map(tag -> new EnterpriseJobTagRow(
                            tag.normalizedValue(),
                            tag.displayValue(),
                            tag.sortOrder()
                    )).toList()
            );
        }
    }

    private void insertEvent(
            long jobId,
            long enterpriseId,
            JobTransition transition,
            String traceId,
            Instant now
    ) {
        JobState before = transition.before();
        EnterpriseJobEventWriteRow event = new EnterpriseJobEventWriteRow(
                jobId,
                transition.eventType(),
                before == null ? null : before.lifecycleStatus(),
                transition.after().lifecycleStatus(),
                before == null ? null : before.version(),
                transition.after().version(),
                transition.after().contentVersion(),
                transition.reason(),
                PrincipalType.ENTERPRISE,
                enterpriseId,
                traceId,
                now
        );
        if (mapper.insertEvent(event) != 1) {
            throw EnterpriseJobException.stateConflict();
        }
    }

    private EnterpriseJobContextRow requireQualifiedContext(
            long enterpriseId,
            boolean forUpdate
    ) {
        if (enterpriseId <= 0) {
            throw AuthorizationException.forbidden();
        }
        EnterpriseJobContextRow context = forUpdate
                ? mapper.findContextForUpdate(enterpriseId)
                : mapper.findContext(enterpriseId);
        if (context == null
                || context.linkedCompanyId() == null
                || context.companyId() == null
                || !context.linkedCompanyId().equals(context.companyId())) {
            throw AuthorizationException.forbidden();
        }
        if (context.companyReviewStatus() != CompanyReviewStatus.APPROVED) {
            throw EnterpriseJobException.companyNotApproved();
        }
        if (context.accountStatus() != EnterpriseAccountStatus.ACTIVE) {
            throw EnterpriseJobException.enterpriseAccountInactive();
        }
        return context;
    }

    private EnterpriseJobRow requireOwned(long companyId, long jobId) {
        EnterpriseJobRow row = mapper.findOwnedJob(companyId, jobId);
        if (row == null) {
            throw EnterpriseJobException.notFound();
        }
        return row;
    }

    private EnterpriseJobRow requireOwnedForUpdate(long companyId, long jobId) {
        EnterpriseJobRow row = mapper.findOwnedJobForUpdate(companyId, jobId);
        if (row == null) {
            throw EnterpriseJobException.notFound();
        }
        return row;
    }

    private EnterpriseJobDetailView detail(
            EnterpriseJobContextRow context,
            EnterpriseJobRow row
    ) {
        List<EnterpriseJobTagRow> tags = mapper.findTags(row.jobId());
        JobState state = toState(row, tags);
        boolean rejected = row.lifecycleStatus() == JobLifecycleStatus.REJECTED;
        return new EnterpriseJobDetailView(
                row.jobId(),
                row.companyId(),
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
                JobVisibilityPolicy.evaluate(
                        state,
                        context.companyReviewStatus(),
                        context.accountStatus(),
                        clock.instant()
                ),
                rejected ? row.latestRejectionReason() : null,
                rejected ? row.latestRejectionAt() : null,
                row.createdAt(),
                row.updatedAt(),
                mapper.findRecentEvents(row.jobId()).stream()
                        .map(this::toEvent)
                        .toList()
        );
    }

    private EnterpriseJobSummaryView toSummary(
            EnterpriseJobRow row,
            EnterpriseJobContextRow context
    ) {
        JobState state = toState(row, List.of());
        return new EnterpriseJobSummaryView(
                row.jobId(),
                row.title(),
                row.employmentType(),
                row.city(),
                row.salaryMin(),
                row.salaryMax(),
                row.salaryDescription(),
                row.urgent(),
                row.lifecycleStatus(),
                row.version(),
                row.contentVersion(),
                row.submittedAt(),
                row.publishedAt(),
                row.expiresAt(),
                JobVisibilityPolicy.evaluate(
                        state,
                        context.companyReviewStatus(),
                        context.accountStatus(),
                        clock.instant()
                ),
                row.lifecycleStatus() == JobLifecycleStatus.REJECTED
                        ? row.latestRejectionReason()
                        : null,
                row.updatedAt()
        );
    }

    private EnterpriseJobEventView toEvent(EnterpriseJobEventRow row) {
        return new EnterpriseJobEventView(
                row.eventId(),
                row.eventType(),
                row.beforeStatus(),
                row.afterStatus(),
                row.jobVersionBefore(),
                row.jobVersionAfter(),
                row.contentVersion(),
                row.reason(),
                row.occurredAt()
        );
    }

    private JobState toState(
            EnterpriseJobRow row,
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

    private JobContent content(EnterpriseJobContentCommand command) {
        if (command == null) {
            throw EnterpriseJobException.validationFailed();
        }
        return translate(command::toContent);
    }

    private <T> T translate(JobRule<T> rule) {
        try {
            return rule.apply();
        } catch (JobRuleException exception) {
            throw switch (exception.violation()) {
                case EXPIRATION_INVALID ->
                        EnterpriseJobException.expirationInvalid();
                case VERSION_CONFLICT ->
                        EnterpriseJobException.versionConflict();
                case STATE_CONFLICT ->
                        EnterpriseJobException.stateConflict();
                case REVIEW_CHANGE_REQUIRED ->
                        EnterpriseJobException.reviewChangeRequired();
                case REVIEW_VERSION_CONFLICT ->
                        EnterpriseJobException.reviewVersionConflict();
                case APPROVED_CONTENT_REQUIRED ->
                        EnterpriseJobException.approvedContentRequired();
                case COMPANY_NOT_APPROVED ->
                        EnterpriseJobException.companyNotApproved();
                case ENTERPRISE_ACCOUNT_INACTIVE ->
                        EnterpriseJobException.enterpriseAccountInactive();
                case CONTENT_INVALID, CONTENT_INCOMPLETE, TAG_INVALID,
                     TAG_LIMIT_EXCEEDED, REVIEW_REASON_REQUIRED,
                     STATE_SNAPSHOT_INVALID ->
                        EnterpriseJobException.validationFailed();
            };
        } catch (NullPointerException exception) {
            throw EnterpriseJobException.validationFailed();
        }
    }

    private static void validateTrace(String traceId) {
        if (traceId == null
                || traceId.isBlank()
                || traceId.length() > 64) {
            throw EnterpriseJobException.validationFailed();
        }
    }

    private static void requirePositiveJobId(long jobId) {
        if (jobId <= 0) {
            throw EnterpriseJobException.notFound();
        }
    }

    @FunctionalInterface
    private interface JobRule<T> {
        T apply();
    }

    @FunctionalInterface
    private interface TransitionOperation {
        JobTransition apply(
                JobState current,
                EnterpriseJobContextRow context,
                Instant now
        );
    }
}
