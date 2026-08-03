package com.careercompanion.recruitment.application.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.recruitment.application.domain.ApplicationActorType;
import com.careercompanion.recruitment.application.domain.ApplicationRuleException;
import com.careercompanion.recruitment.application.domain.ApplicationState;
import com.careercompanion.recruitment.application.domain.ApplicationStateMachine;
import com.careercompanion.recruitment.application.domain.ApplicationTransition;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.ApplicationInsert;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.EventWrite;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.JobRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.ResumeRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.RootRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.SnapshotRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.SnapshotWrite;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.WithdrawWrite;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
@Profile("identity")
public class ApplicantApplicationService {

    private static final Pattern IDEMPOTENCY_KEY =
            Pattern.compile("^[A-Za-z0-9._:-]{8,64}$");

    private final ApplicantApplicationMapper mapper;
    private final Clock clock;
    private final ApplicationSnapshotFactory snapshots;
    private final ApplicationActionCoordinator actions;

    @Autowired
    public ApplicantApplicationService(
            ApplicantApplicationMapper mapper,
            ApplicationActionCoordinator actions
    ) {
        this(
                mapper,
                Clock.systemUTC(),
                new ApplicationSnapshotFactory(),
                actions
        );
    }

    ApplicantApplicationService(
            ApplicantApplicationMapper mapper,
            Clock clock,
            ApplicationSnapshotFactory snapshots,
            ApplicationActionCoordinator actions
    ) {
        this.mapper = mapper;
        this.clock = clock;
        this.snapshots = snapshots;
        this.actions = actions;
    }

    @Transactional
    public ApplicantApplicationViews.Submission submit(
            long applicantId,
            long jobId,
            long resumeId,
            String idempotencyKey,
            String traceId
    ) {
        requireApplicant(applicantId);
        requirePositive(jobId);
        requirePositive(resumeId);
        String key = normalizeIdempotencyKey(idempotencyKey);
        validateTrace(traceId);
        String requestHash = snapshots.requestHash(jobId, resumeId);

        RootRow replay = mapper.findByIdempotency(applicantId, key);
        if (replay != null) {
            return replay(replay, requestHash);
        }

        Instant now = clock.instant();
        JobRow job = mapper.findVisibleJobForUpdate(jobId, now);
        if (job == null) {
            throw ApplicantApplicationException.jobNotFound();
        }
        ResumeRow resume = mapper.findOwnedResumeForUpdate(
                applicantId,
                resumeId
        );
        if (resume == null) {
            throw ApplicantApplicationException.resumeNotFound();
        }
        if (!"ACTIVE".equals(resume.status())) {
            throw ApplicantApplicationException.resumeNotActive();
        }

        ApplicationSnapshotFactory.Snapshot snapshot = snapshots.create(
                resume,
                mapper.findEducation(resumeId),
                mapper.findExperiences(resumeId),
                mapper.findSkills(resumeId)
        );
        ApplicationTransition transition = ApplicationStateMachine.submit(
                ApplicationActorType.USER,
                now
        );
        ApplicationInsert insert = new ApplicationInsert(
                applicantId,
                job.companyId(),
                job.jobId(),
                resume.id(),
                resume.version(),
                job.jobContentVersion(),
                job.jobTitle(),
                job.companyName(),
                key,
                requestHash,
                now
        );
        try {
            if (mapper.insertApplication(insert) != 1
                    || insert.getId() == null) {
                throw ApplicantApplicationException.stateConflict();
            }
        } catch (DuplicateKeyException exception) {
            return resolveDuplicate(
                    applicantId,
                    jobId,
                    key,
                    requestHash
            );
        }

        long applicationId = insert.getId();
        if (mapper.insertSnapshot(new SnapshotWrite(
                applicationId,
                resume.title(),
                resume.templateCode(),
                resume.name(),
                resume.phone(),
                resume.email(),
                resume.targetPosition(),
                resume.avatarUrl(),
                resume.completeness(),
                snapshot.json(),
                snapshot.contentHash(),
                now
        )) != 1) {
            throw ApplicantApplicationException.stateConflict();
        }
        if (mapper.insertEvent(event(
                applicationId,
                applicantId,
                transition,
                traceId,
                now
        )) != 1) {
            throw ApplicantApplicationException.stateConflict();
        }
        long eventId = requireEventId(
                applicationId,
                transition.after().version()
        );
        actions.afterAction(
                transition.action(),
                null,
                eventId,
                transition.after().version(),
                applicationId,
                applicantId,
                job.companyId(),
                job.jobTitle(),
                now,
                traceId
        );
        return new ApplicantApplicationViews.Submission(
                detail(applicantId, applicationId),
                true
        );
    }

    @Transactional(readOnly = true)
    public ApplicantApplicationViews.Page list(
            long applicantId,
            ApplicantApplicationQuery query
    ) {
        requireApplicant(applicantId);
        Objects.requireNonNull(query, "query");
        long total = mapper.count(applicantId, query);
        List<ApplicantApplicationViews.Summary> items =
                query.offset() >= total
                        ? List.of()
                        : mapper.findPage(applicantId, query).stream()
                                .map(this::summary)
                                .toList();
        return new ApplicantApplicationViews.Page(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public ApplicantApplicationViews.Detail get(
            long applicantId,
            long applicationId
    ) {
        requireApplicant(applicantId);
        requirePositive(applicationId);
        return detail(applicantId, applicationId);
    }

    @Transactional
    public ApplicantApplicationViews.Detail withdraw(
            long applicantId,
            long applicationId,
            long expectedVersion,
            String reason,
            String traceId
    ) {
        requireApplicant(applicantId);
        requirePositive(applicationId);
        if (expectedVersion < 0) {
            throw ApplicantApplicationException.validationFailed();
        }
        validateTrace(traceId);
        RootRow currentRow = mapper.findOwnedForUpdate(
                applicantId,
                applicationId
        );
        if (currentRow == null) {
            throw ApplicantApplicationException.notFound();
        }
        Instant now = clock.instant();
        ApplicationTransition transition = translate(() ->
                ApplicationStateMachine.withdraw(
                        state(currentRow),
                        expectedVersion,
                        ApplicationActorType.USER,
                        reason,
                        now
                )
        );
        if (mapper.withdraw(new WithdrawWrite(
                applicationId,
                applicantId,
                transition.before().status(),
                transition.before().version(),
                transition.after().status(),
                transition.after().version(),
                now,
                transition.after().terminalAt()
        )) != 1) {
            throw ApplicantApplicationException.versionConflict();
        }
        if (mapper.insertEvent(event(
                applicationId,
                applicantId,
                transition,
                traceId,
                now
        )) != 1) {
            throw ApplicantApplicationException.stateConflict();
        }
        long eventId = requireEventId(
                applicationId,
                transition.after().version()
        );
        actions.afterAction(
                transition.action(),
                transition.before().status(),
                eventId,
                transition.after().version(),
                applicationId,
                applicantId,
                currentRow.companyId(),
                currentRow.jobTitleSnapshot(),
                now,
                traceId
        );
        return detail(applicantId, applicationId);
    }

    private ApplicantApplicationViews.Submission resolveDuplicate(
            long applicantId,
            long jobId,
            String key,
            String requestHash
    ) {
        RootRow keyed = mapper.findByIdempotency(applicantId, key);
        if (keyed != null) {
            return replay(keyed, requestHash);
        }
        if (mapper.findByApplicantAndJob(applicantId, jobId) != null) {
            throw ApplicantApplicationException.alreadyExists();
        }
        throw ApplicantApplicationException.alreadyExists();
    }

    private ApplicantApplicationViews.Submission replay(
            RootRow row,
            String requestHash
    ) {
        if (!row.submissionRequestHash().equals(requestHash)) {
            throw ApplicantApplicationException.idempotencyConflict();
        }
        return new ApplicantApplicationViews.Submission(
                detail(row.applicantId(), row.id()),
                false
        );
    }

    private ApplicantApplicationViews.Detail detail(
            long applicantId,
            long applicationId
    ) {
        RootRow row = mapper.findOwned(applicantId, applicationId);
        if (row == null) {
            throw ApplicantApplicationException.notFound();
        }
        SnapshotRow snapshot = mapper.findSnapshot(applicationId);
        if (snapshot == null) {
            throw new IllegalStateException(
                    "Application resume snapshot is missing"
            );
        }
        return new ApplicantApplicationViews.Detail(
                row.id(),
                row.jobId(),
                row.jobTitleSnapshot(),
                row.companyId(),
                row.companyNameSnapshot(),
                row.status(),
                row.version(),
                row.submittedAt(),
                row.updatedAt(),
                row.terminalAt(),
                snapshots.toView(snapshot),
                mapper.findTimeline(applicationId).stream()
                        .map(event -> new ApplicantApplicationViews.Event(
                                event.id(),
                                event.action(),
                                event.beforeStatus(),
                                event.afterStatus(),
                                event.beforeVersion(),
                                event.afterVersion(),
                                event.actorType(),
                                event.reason(),
                                event.occurredAt()
                        ))
                        .toList()
        );
    }

    private ApplicantApplicationViews.Summary summary(RootRow row) {
        return new ApplicantApplicationViews.Summary(
                row.id(),
                row.jobId(),
                row.jobTitleSnapshot(),
                row.companyId(),
                row.companyNameSnapshot(),
                row.status(),
                row.version(),
                row.submittedAt(),
                row.updatedAt(),
                row.terminalAt()
        );
    }

    private ApplicationState state(RootRow row) {
        return new ApplicationState(
                row.status(),
                row.version(),
                row.submittedAt(),
                row.updatedAt(),
                row.terminalAt()
        );
    }

    private EventWrite event(
            long applicationId,
            long applicantId,
            ApplicationTransition transition,
            String traceId,
            Instant now
    ) {
        ApplicationState before = transition.before();
        return new EventWrite(
                applicationId,
                transition.action(),
                before == null ? null : before.status(),
                transition.after().status(),
                before == null ? null : before.version(),
                transition.after().version(),
                transition.actorType(),
                applicantId,
                transition.reason(),
                now,
                traceId
        );
    }

    private long requireEventId(long applicationId, long afterVersion) {
        Long eventId = mapper.findEventId(applicationId, afterVersion);
        if (eventId == null || eventId <= 0) {
            throw ApplicantApplicationException.stateConflict();
        }
        return eventId;
    }

    private <T> T translate(Rule<T> rule) {
        try {
            return rule.apply();
        } catch (ApplicationRuleException exception) {
            throw switch (exception.violation()) {
                case VERSION_CONFLICT ->
                        ApplicantApplicationException.versionConflict();
                case STATE_CONFLICT ->
                        ApplicantApplicationException.stateConflict();
                case WITHDRAW_REASON_INVALID ->
                        ApplicantApplicationException.validationFailed();
                case OCCURRED_AT_INVALID ->
                        ApplicantApplicationException.stateConflict();
                default -> ApplicantApplicationException.stateConflict();
            };
        }
    }

    private String normalizeIdempotencyKey(String value) {
        if (value == null) {
            throw ApplicantApplicationException.idempotencyKeyInvalid();
        }
        String normalized = value.trim();
        if (!IDEMPOTENCY_KEY.matcher(normalized).matches()) {
            throw ApplicantApplicationException.idempotencyKeyInvalid();
        }
        return normalized;
    }

    private void requireApplicant(long applicantId) {
        if (applicantId <= 0) {
            throw AuthorizationException.forbidden();
        }
    }

    private void requirePositive(long value) {
        if (value <= 0) {
            throw ApplicantApplicationException.validationFailed();
        }
    }

    private void validateTrace(String traceId) {
        if (traceId == null
                || traceId.isBlank()
                || traceId.length() > 64) {
            throw ApplicantApplicationException.validationFailed();
        }
    }

    @FunctionalInterface
    private interface Rule<T> {
        T apply();
    }
}
