package com.careercompanion.recruitment.interview.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.interview.domain.InterviewActorType;
import com.careercompanion.recruitment.interview.domain.InterviewDetails;
import com.careercompanion.recruitment.interview.domain.InterviewMethod;
import com.careercompanion.recruitment.interview.domain.InterviewRuleException;
import com.careercompanion.recruitment.interview.domain.InterviewState;
import com.careercompanion.recruitment.interview.domain.InterviewStateMachine;
import com.careercompanion.recruitment.interview.domain.InterviewStatus;
import com.careercompanion.recruitment.interview.domain.InterviewTransition;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.ApplicationRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EnterpriseContextRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EventWrite;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.InterviewRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.InterviewWrite;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.TransitionWrite;
import com.careercompanion.recruitment.notification.application.NotificationWriter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

@Service
@Profile("identity")
public class EnterpriseInterviewService {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private final InterviewMapper mapper;
    private final NotificationWriter notifications;
    private final Clock clock;

    @Autowired
    public EnterpriseInterviewService(
            InterviewMapper mapper,
            NotificationWriter notifications
    ) {
        this(mapper, notifications, Clock.systemUTC());
    }

    EnterpriseInterviewService(
            InterviewMapper mapper,
            NotificationWriter notifications,
            Clock clock
    ) {
        this.mapper = mapper;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional
    public InterviewViews.Detail schedule(
            long enterpriseId,
            long applicationId,
            String scheduledStartAt,
            Integer durationMinutes,
            InterviewMethod method,
            String locationDetails,
            String enterpriseNote,
            String traceId
    ) {
        requirePositive(applicationId);
        validateTrace(traceId);
        EnterpriseContextRow context = requireContext(enterpriseId, true);
        ApplicationRow application = mapper.findApplicationForSchedule(
                context.companyId(),
                applicationId
        );
        if (application == null) {
            throw InterviewException.notFound();
        }
        if (application.status() != ApplicationStatus.INTERVIEW) {
            throw InterviewException.applicationStateConflict();
        }
        if (mapper.findActiveByApplication(applicationId) != null) {
            throw InterviewException.activeScheduleExists();
        }
        int roundNo = nextRound(applicationId);
        Instant now = now();
        InterviewDetails details = details(
                scheduledStartAt,
                durationMinutes == null ? 60 : durationMinutes,
                method,
                locationDetails,
                enterpriseNote
        );
        InterviewTransition transition = translate(() ->
                InterviewStateMachine.schedule(
                        InterviewActorType.ENTERPRISE,
                        details,
                        now
                )
        );
        InterviewState after = transition.after();
        InterviewWrite row = new InterviewWrite(
                application.id(),
                application.applicantId(),
                application.companyId(),
                application.jobId(),
                roundNo,
                after.details().method(),
                after.details().scheduledStartAt(),
                after.details().durationMinutes(),
                after.details().locationDetails(),
                after.details().enterpriseNote(),
                after.status(),
                after.applicantResponse(),
                after.version(),
                after.terminalAt(),
                after.createdAt(),
                after.updatedAt()
        );
        try {
            if (mapper.insertInterview(row) != 1 || row.getId() == null) {
                throw InterviewException.stateConflict();
            }
        } catch (DuplicateKeyException exception) {
            throw InterviewException.activeScheduleExists();
        }
        EventWrite event = event(
                row.getId(),
                transition,
                enterpriseId,
                traceId
        );
        insertEvent(event);
        notifications.interview(
                transition.action(),
                event.getId(),
                transition.after().version(),
                row.getId(),
                application.applicantId(),
                application.companyId(),
                application.jobTitleSnapshot(),
                false,
                now
        );
        return detailByCompany(context.companyId(), row.getId());
    }

    @Transactional(readOnly = true)
    public InterviewViews.Page list(
            long enterpriseId,
            EnterpriseInterviewQuery query
    ) {
        Objects.requireNonNull(query, "query");
        EnterpriseContextRow context = requireContext(enterpriseId, false);
        long total = mapper.countEnterprise(context.companyId(), query);
        List<InterviewViews.Summary> items = query.offset() >= total
                ? List.of()
                : mapper.findEnterprisePage(
                        context.companyId(),
                        query
                ).stream().map(InterviewAssembler::summary).toList();
        return new InterviewViews.Page(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public InterviewViews.EnterpriseStats stats(long enterpriseId) {
        EnterpriseContextRow context = requireContext(enterpriseId, false);
        Instant todayStart = clock.instant().atZone(SHANGHAI)
                .toLocalDate().atStartOfDay(SHANGHAI).toInstant();
        InterviewMapper.EnterpriseInterviewStatsRow row =
                mapper.enterpriseStats(
                        context.companyId(),
                        todayStart,
                        todayStart.atZone(SHANGHAI).plusDays(1).toInstant(),
                        todayStart.atZone(SHANGHAI).plusDays(7).toInstant()
                );
        return new InterviewViews.EnterpriseStats(
                row.todayCount(),
                row.upcoming7DaysCount(),
                row.finishedCount(),
                row.cancelledCount()
        );
    }

    @Transactional(readOnly = true)
    public InterviewViews.Detail get(
            long enterpriseId,
            long interviewId
    ) {
        requirePositive(interviewId);
        EnterpriseContextRow context = requireContext(enterpriseId, false);
        return detailByCompany(context.companyId(), interviewId);
    }

    @Transactional
    public InterviewViews.Detail reschedule(
            long enterpriseId,
            long interviewId,
            long expectedVersion,
            String scheduledStartAt,
            int durationMinutes,
            InterviewMethod method,
            String locationDetails,
            String enterpriseNote,
            String traceId
    ) {
        requirePositive(interviewId);
        requireVersion(expectedVersion);
        validateTrace(traceId);
        EnterpriseContextRow context = requireContext(enterpriseId, true);
        InterviewRow row = requireCompanyForUpdate(
                context.companyId(),
                interviewId
        );
        Instant now = now();
        InterviewTransition transition = translate(() ->
                InterviewStateMachine.reschedule(
                        InterviewAssembler.state(row),
                        expectedVersion,
                        InterviewActorType.ENTERPRISE,
                        details(
                                scheduledStartAt,
                                durationMinutes,
                                method,
                                locationDetails,
                                enterpriseNote
                        ),
                        now
                )
        );
        persist(
                row,
                transition,
                enterpriseId,
                traceId,
                false,
                now
        );
        return detailByCompany(context.companyId(), interviewId);
    }

    @Transactional
    public InterviewViews.Detail transition(
            long enterpriseId,
            long interviewId,
            InterviewStatus targetStatus,
            long expectedVersion,
            String reason,
            boolean reasonPresent,
            String traceId
    ) {
        requirePositive(interviewId);
        requireVersion(expectedVersion);
        validateTrace(traceId);
        if (targetStatus == null) {
            throw InterviewException.validationFailed();
        }
        if (targetStatus != InterviewStatus.CANCELLED && reasonPresent) {
            throw InterviewException.validationFailed();
        }
        EnterpriseContextRow context = requireContext(enterpriseId, true);
        InterviewRow row = requireCompanyForUpdate(
                context.companyId(),
                interviewId
        );
        Instant now = now();
        InterviewTransition transition = translate(() -> switch (
                targetStatus
        ) {
            case CANCELLED -> InterviewStateMachine.cancel(
                    InterviewAssembler.state(row),
                    expectedVersion,
                    InterviewActorType.ENTERPRISE,
                    reason,
                    now
            );
            case COMPLETED -> InterviewStateMachine.complete(
                    InterviewAssembler.state(row),
                    expectedVersion,
                    InterviewActorType.ENTERPRISE,
                    now
            );
            case NO_SHOW -> InterviewStateMachine.markNoShow(
                    InterviewAssembler.state(row),
                    expectedVersion,
                    InterviewActorType.ENTERPRISE,
                    now
            );
            default -> throw InterviewException.validationFailed();
        });
        persist(
                row,
                transition,
                enterpriseId,
                traceId,
                false,
                now
        );
        return detailByCompany(context.companyId(), interviewId);
    }

    private void persist(
            InterviewRow row,
            InterviewTransition transition,
            long actorId,
            String traceId,
            boolean autoCancelForEnterprise,
            Instant now
    ) {
        if (mapper.transition(write(row, transition, now)) != 1) {
            throw InterviewException.versionConflict();
        }
        EventWrite event = event(
                row.id(),
                transition,
                actorId,
                traceId
        );
        insertEvent(event);
        notifications.interview(
                transition.action(),
                event.getId(),
                transition.after().version(),
                row.id(),
                row.applicantId(),
                row.companyId(),
                row.jobTitle(),
                autoCancelForEnterprise,
                now
        );
    }

    private TransitionWrite write(
            InterviewRow row,
            InterviewTransition transition,
            Instant now
    ) {
        InterviewState before = transition.before();
        InterviewState after = transition.after();
        return new TransitionWrite(
                row.id(),
                row.applicantId(),
                row.companyId(),
                before.status(),
                before.applicantResponse(),
                before.version(),
                after.status(),
                after.applicantResponse(),
                after.version(),
                after.details().method(),
                after.details().scheduledStartAt(),
                after.details().durationMinutes(),
                after.details().locationDetails(),
                after.details().enterpriseNote(),
                after.terminalAt(),
                now
        );
    }

    private EventWrite event(
            long interviewId,
            InterviewTransition transition,
            Long actorId,
            String traceId
    ) {
        InterviewState before = transition.before();
        InterviewState after = transition.after();
        return new EventWrite(
                interviewId,
                transition.action(),
                before == null ? null : before.status(),
                after.status(),
                before == null ? null : before.applicantResponse(),
                after.applicantResponse(),
                before == null ? null : before.version(),
                after.version(),
                after.details().scheduledStartAt(),
                after.details().durationMinutes(),
                after.details().method(),
                after.details().locationDetails(),
                after.details().enterpriseNote(),
                transition.actorType(),
                actorId,
                transition.reason(),
                after.updatedAt(),
                traceId
        );
    }

    private void insertEvent(EventWrite event) {
        if (mapper.insertEvent(event) != 1 || event.getId() == null) {
            throw InterviewException.stateConflict();
        }
    }

    private InterviewViews.Detail detailByCompany(
            long companyId,
            long interviewId
    ) {
        InterviewRow row = mapper.findOwnedByCompany(companyId, interviewId);
        if (row == null) {
            throw InterviewException.notFound();
        }
        return InterviewAssembler.detail(mapper, row);
    }

    private InterviewRow requireCompanyForUpdate(
            long companyId,
            long interviewId
    ) {
        InterviewRow row = mapper.findOwnedByCompanyForUpdate(
                companyId,
                interviewId
        );
        if (row == null) {
            throw InterviewException.notFound();
        }
        return row;
    }

    private EnterpriseContextRow requireContext(
            long enterpriseId,
            boolean write
    ) {
        if (enterpriseId <= 0) {
            throw AuthorizationException.forbidden();
        }
        EnterpriseContextRow row = write
                ? mapper.findEnterpriseContextForUpdate(enterpriseId)
                : mapper.findEnterpriseContext(enterpriseId);
        boolean readable = row != null
                && (row.accountStatus() == EnterpriseAccountStatus.ACTIVE
                || row.accountStatus()
                == EnterpriseAccountStatus.PENDING_REVIEW);
        boolean writable = readable
                && row.accountStatus() == EnterpriseAccountStatus.ACTIVE
                && row.companyReviewStatus() == CompanyReviewStatus.APPROVED;
        if (!readable || (write && !writable)) {
            throw AuthorizationException.forbidden();
        }
        return row;
    }

    private int nextRound(long applicationId) {
        Integer maximum = mapper.findMaxRound(applicationId);
        try {
            return maximum == null ? 1 : Math.addExact(maximum, 1);
        } catch (ArithmeticException exception) {
            throw InterviewException.stateConflict();
        }
    }

    private InterviewDetails details(
            String scheduledStartAt,
            int durationMinutes,
            InterviewMethod method,
            String locationDetails,
            String enterpriseNote
    ) {
        try {
            return new InterviewDetails(
                    InterviewTimeCodec.parseRequired(scheduledStartAt),
                    durationMinutes,
                    method,
                    locationDetails,
                    enterpriseNote
            );
        } catch (InterviewException exception) {
            throw exception;
        } catch (InterviewRuleException | NullPointerException exception) {
            throw InterviewException.validationFailed();
        }
    }

    private <T> T translate(Rule<T> rule) {
        try {
            return rule.apply();
        } catch (InterviewRuleException exception) {
            throw switch (exception.violation()) {
                case DETAILS_INVALID, DECLINE_REASON_INVALID ->
                        InterviewException.validationFailed();
                case CANCELLATION_REASON_REQUIRED ->
                        InterviewException.cancellationReasonRequired();
                case VERSION_CONFLICT ->
                        InterviewException.versionConflict();
                case TIME_CONFLICT -> InterviewException.timeConflict();
                default -> InterviewException.stateConflict();
            };
        }
    }

    private Instant now() {
        return InterviewTimeCodec.truncate(clock.instant());
    }

    private void requirePositive(long value) {
        if (value <= 0) {
            throw InterviewException.validationFailed();
        }
    }

    private void requireVersion(long version) {
        if (version < 0) {
            throw InterviewException.validationFailed();
        }
    }

    private void validateTrace(String traceId) {
        if (traceId == null
                || traceId.isBlank()
                || traceId.length() > 64) {
            throw InterviewException.validationFailed();
        }
    }

    @FunctionalInterface
    private interface Rule<T> {
        T apply();
    }
}
