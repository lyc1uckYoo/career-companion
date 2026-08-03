package com.careercompanion.recruitment.application.enterprise.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.recruitment.application.domain.ApplicationActorType;
import com.careercompanion.recruitment.application.domain.ApplicationRuleException;
import com.careercompanion.recruitment.application.domain.ApplicationState;
import com.careercompanion.recruitment.application.domain.ApplicationStateMachine;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.application.domain.ApplicationTransition;
import com.careercompanion.recruitment.application.application.ApplicationActionCoordinator;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.ContextRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.EventWrite;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.RootRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.SnapshotRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.SummaryRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.TransitionWrite;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

@Service
@Profile("identity")
public class EnterpriseApplicationService {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private final EnterpriseApplicationMapper mapper;
    private final Clock clock;
    private final EnterpriseApplicationSnapshotReader snapshots;
    private final ApplicationActionCoordinator actions;

    @Autowired
    public EnterpriseApplicationService(
            EnterpriseApplicationMapper mapper,
            ApplicationActionCoordinator actions
    ) {
        this(
                mapper,
                Clock.systemUTC(),
                new EnterpriseApplicationSnapshotReader(),
                actions
        );
    }

    EnterpriseApplicationService(
            EnterpriseApplicationMapper mapper,
            Clock clock,
            EnterpriseApplicationSnapshotReader snapshots,
            ApplicationActionCoordinator actions
    ) {
        this.mapper = mapper;
        this.clock = clock;
        this.snapshots = snapshots;
        this.actions = actions;
    }

    @Transactional(readOnly = true)
    public EnterpriseApplicationViews.Page list(
            long enterpriseId,
            EnterpriseApplicationQuery query
    ) {
        Objects.requireNonNull(query, "query");
        ContextRow context = requireQualifiedContext(enterpriseId, false);
        long total = mapper.count(context.companyId(), query);
        List<EnterpriseApplicationViews.Summary> items =
                query.offset() >= total
                        ? List.of()
                        : mapper.findPage(context.companyId(), query).stream()
                                .map(this::summary)
                                .toList();
        return new EnterpriseApplicationViews.Page(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public EnterpriseApplicationViews.Stats stats(long enterpriseId) {
        ContextRow context = requireQualifiedContext(enterpriseId, false);
        Instant todayStart = clock.instant().atZone(SHANGHAI)
                .toLocalDate().atStartOfDay(SHANGHAI).toInstant();
        EnterpriseApplicationMapper.ApplicationStatsRow row = mapper.stats(
                context.companyId(),
                todayStart,
                todayStart.atZone(SHANGHAI).plusDays(1).toInstant()
        );
        return new EnterpriseApplicationViews.Stats(
                row.pendingCount(),
                row.todayNewCount(),
                row.interviewingCount(),
                row.offerCount()
        );
    }

    @Transactional(readOnly = true)
    public EnterpriseApplicationViews.Detail get(
            long enterpriseId,
            long applicationId
    ) {
        requirePositive(applicationId);
        ContextRow context = requireQualifiedContext(enterpriseId, false);
        return detail(
                context.companyId(),
                requireOwned(context.companyId(), applicationId)
        );
    }

    @Transactional
    public EnterpriseApplicationViews.Detail transition(
            long enterpriseId,
            long applicationId,
            ApplicationStatus targetStatus,
            long expectedVersion,
            String reason,
            String traceId
    ) {
        requirePositive(applicationId);
        if (expectedVersion < 0 || targetStatus == null) {
            throw EnterpriseApplicationException.validationFailed();
        }
        validateTrace(traceId);
        ContextRow context = requireQualifiedContext(enterpriseId, true);
        RootRow row = requireOwnedForUpdate(
                context.companyId(),
                applicationId
        );
        Instant now = clock.instant();
        ApplicationTransition transition = translate(() ->
                deriveTransition(
                        state(row),
                        expectedVersion,
                        targetStatus,
                        reason,
                        now
                )
        );
        if (mapper.transition(new TransitionWrite(
                row.id(),
                context.companyId(),
                transition.before().status(),
                transition.before().version(),
                transition.after().status(),
                transition.after().version(),
                now,
                transition.after().terminalAt()
        )) != 1) {
            throw EnterpriseApplicationException.versionConflict();
        }
        if (mapper.insertEvent(new EventWrite(
                row.id(),
                transition.action(),
                transition.before().status(),
                transition.after().status(),
                transition.before().version(),
                transition.after().version(),
                ApplicationActorType.ENTERPRISE,
                enterpriseId,
                transition.reason(),
                now,
                traceId
        )) != 1) {
            throw EnterpriseApplicationException.stateConflict();
        }
        long eventId = requireEventId(
                row.id(),
                transition.after().version()
        );
        actions.afterAction(
                transition.action(),
                transition.before().status(),
                eventId,
                transition.after().version(),
                row.id(),
                row.applicantId(),
                row.companyId(),
                row.jobTitleSnapshot(),
                now,
                traceId
        );
        return detail(
                context.companyId(),
                requireOwned(context.companyId(), applicationId)
        );
    }

    private ApplicationTransition deriveTransition(
            ApplicationState current,
            long expectedVersion,
            ApplicationStatus targetStatus,
            String reason,
            Instant now
    ) {
        if (targetStatus != ApplicationStatus.REJECTED
                && reason != null
                && !reason.trim().isEmpty()) {
            throw EnterpriseApplicationException.validationFailed();
        }
        return switch (targetStatus) {
            case SCREENING -> ApplicationStateMachine.startScreening(
                    current,
                    expectedVersion,
                    ApplicationActorType.ENTERPRISE,
                    now
            );
            case INTERVIEW -> ApplicationStateMachine.enterInterview(
                    current,
                    expectedVersion,
                    ApplicationActorType.ENTERPRISE,
                    now
            );
            case OFFER -> ApplicationStateMachine.makeOffer(
                    current,
                    expectedVersion,
                    ApplicationActorType.ENTERPRISE,
                    now
            );
            case REJECTED -> ApplicationStateMachine.reject(
                    current,
                    expectedVersion,
                    ApplicationActorType.ENTERPRISE,
                    reason,
                    now
            );
            default -> throw EnterpriseApplicationException.validationFailed();
        };
    }

    private ContextRow requireQualifiedContext(
            long enterpriseId,
            boolean forUpdate
    ) {
        if (enterpriseId <= 0) {
            throw AuthorizationException.forbidden();
        }
        ContextRow context = forUpdate
                ? mapper.findContextForUpdate(enterpriseId)
                : mapper.findContext(enterpriseId);
        if (context == null
                || context.linkedCompanyId() == null
                || context.companyId() == null
                || !context.linkedCompanyId().equals(context.companyId())
                || context.accountStatus() != EnterpriseAccountStatus.ACTIVE
                || context.companyReviewStatus()
                != CompanyReviewStatus.APPROVED) {
            throw AuthorizationException.forbidden();
        }
        return context;
    }

    private RootRow requireOwned(long companyId, long applicationId) {
        RootRow row = mapper.findOwned(companyId, applicationId);
        if (row == null) {
            throw EnterpriseApplicationException.notFound();
        }
        return row;
    }

    private RootRow requireOwnedForUpdate(
            long companyId,
            long applicationId
    ) {
        RootRow row = mapper.findOwnedForUpdate(companyId, applicationId);
        if (row == null) {
            throw EnterpriseApplicationException.notFound();
        }
        return row;
    }

    private EnterpriseApplicationViews.Detail detail(
            long companyId,
            RootRow row
    ) {
        if (row.companyId() != companyId) {
            throw EnterpriseApplicationException.notFound();
        }
        SnapshotRow snapshot = mapper.findSnapshot(row.id());
        if (snapshot == null) {
            throw new IllegalStateException(
                    "Application resume snapshot is missing"
            );
        }
        return new EnterpriseApplicationViews.Detail(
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
                mapper.findTimeline(row.id()).stream()
                        .map(event -> new EnterpriseApplicationViews.Event(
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

    private EnterpriseApplicationViews.Summary summary(SummaryRow row) {
        return new EnterpriseApplicationViews.Summary(
                row.id(),
                row.jobId(),
                row.jobTitleSnapshot(),
                row.companyId(),
                row.companyNameSnapshot(),
                row.status(),
                row.version(),
                row.applicantName(),
                row.email(),
                row.targetPosition(),
                row.completeness(),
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

    private <T> T translate(Rule<T> rule) {
        try {
            return rule.apply();
        } catch (ApplicationRuleException exception) {
            throw switch (exception.violation()) {
                case VERSION_CONFLICT ->
                        EnterpriseApplicationException.versionConflict();
                case REJECTION_REASON_REQUIRED ->
                        EnterpriseApplicationException
                                .rejectionReasonRequired();
                case STATE_CONFLICT, OCCURRED_AT_INVALID ->
                        EnterpriseApplicationException.stateConflict();
                default -> EnterpriseApplicationException.stateConflict();
            };
        }
    }

    private long requireEventId(long applicationId, long afterVersion) {
        Long eventId = mapper.findEventId(applicationId, afterVersion);
        if (eventId == null || eventId <= 0) {
            throw EnterpriseApplicationException.stateConflict();
        }
        return eventId;
    }

    private void requirePositive(long value) {
        if (value <= 0) {
            throw EnterpriseApplicationException.validationFailed();
        }
    }

    private void validateTrace(String traceId) {
        if (traceId == null
                || traceId.isBlank()
                || traceId.length() > 64) {
            throw EnterpriseApplicationException.validationFailed();
        }
    }

    @FunctionalInterface
    private interface Rule<T> {
        T apply();
    }
}
