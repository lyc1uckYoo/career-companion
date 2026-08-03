package com.careercompanion.recruitment.interview.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.recruitment.interview.domain.InterviewActorType;
import com.careercompanion.recruitment.interview.domain.InterviewResponse;
import com.careercompanion.recruitment.interview.domain.InterviewRuleException;
import com.careercompanion.recruitment.interview.domain.InterviewState;
import com.careercompanion.recruitment.interview.domain.InterviewStateMachine;
import com.careercompanion.recruitment.interview.domain.InterviewTransition;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EventWrite;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.InterviewRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.TransitionWrite;
import com.careercompanion.recruitment.notification.application.NotificationWriter;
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
public class ApplicantInterviewService {

    private final InterviewMapper mapper;
    private final NotificationWriter notifications;
    private final Clock clock;

    @Autowired
    public ApplicantInterviewService(
            InterviewMapper mapper,
            NotificationWriter notifications
    ) {
        this(mapper, notifications, Clock.systemUTC());
    }

    ApplicantInterviewService(
            InterviewMapper mapper,
            NotificationWriter notifications,
            Clock clock
    ) {
        this.mapper = mapper;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public InterviewViews.Page list(
            long applicantId,
            ApplicantInterviewQuery query
    ) {
        requireApplicant(applicantId);
        Objects.requireNonNull(query, "query");
        long total = mapper.countApplicant(applicantId, query);
        List<InterviewViews.Summary> items = query.offset() >= total
                ? List.of()
                : mapper.findApplicantPage(applicantId, query).stream()
                        .map(InterviewAssembler::summary)
                        .toList();
        return new InterviewViews.Page(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public InterviewViews.Detail get(
            long applicantId,
            long interviewId
    ) {
        requireApplicant(applicantId);
        requirePositive(interviewId);
        return detail(applicantId, interviewId);
    }

    @Transactional
    public InterviewViews.Detail respond(
            long applicantId,
            long interviewId,
            InterviewResponse response,
            long expectedVersion,
            String reason,
            boolean reasonPresent,
            String traceId
    ) {
        requireApplicant(applicantId);
        requirePositive(interviewId);
        if (expectedVersion < 0 || response == null) {
            throw InterviewException.validationFailed();
        }
        if (response == InterviewResponse.CONFIRMED && reasonPresent) {
            throw InterviewException.validationFailed();
        }
        if (response == InterviewResponse.PENDING) {
            throw InterviewException.validationFailed();
        }
        validateTrace(traceId);
        InterviewRow row = mapper.findOwnedByApplicantForUpdate(
                applicantId,
                interviewId
        );
        if (row == null) {
            throw InterviewException.notFound();
        }
        Instant now = InterviewTimeCodec.truncate(clock.instant());
        InterviewTransition transition = translate(() ->
                response == InterviewResponse.CONFIRMED
                        ? InterviewStateMachine.confirm(
                                InterviewAssembler.state(row),
                                expectedVersion,
                                InterviewActorType.USER,
                                now
                        )
                        : InterviewStateMachine.decline(
                                InterviewAssembler.state(row),
                                expectedVersion,
                                InterviewActorType.USER,
                                reason,
                                now
                        )
        );
        if (mapper.transition(write(row, transition, now)) != 1) {
            throw InterviewException.versionConflict();
        }
        EventWrite event = event(
                row.id(),
                transition,
                applicantId,
                traceId
        );
        if (mapper.insertEvent(event) != 1 || event.getId() == null) {
            throw InterviewException.stateConflict();
        }
        notifications.interview(
                transition.action(),
                event.getId(),
                transition.after().version(),
                row.id(),
                row.applicantId(),
                row.companyId(),
                row.jobTitle(),
                false,
                now
        );
        return detail(applicantId, interviewId);
    }

    private InterviewViews.Detail detail(
            long applicantId,
            long interviewId
    ) {
        InterviewRow row = mapper.findOwnedByApplicant(
                applicantId,
                interviewId
        );
        if (row == null) {
            throw InterviewException.notFound();
        }
        return InterviewAssembler.detail(mapper, row);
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
            long actorId,
            String traceId
    ) {
        InterviewState before = transition.before();
        InterviewState after = transition.after();
        return new EventWrite(
                interviewId,
                transition.action(),
                before.status(),
                after.status(),
                before.applicantResponse(),
                after.applicantResponse(),
                before.version(),
                after.version(),
                after.details().scheduledStartAt(),
                after.details().durationMinutes(),
                after.details().method(),
                after.details().locationDetails(),
                after.details().enterpriseNote(),
                transition.actorType(),
                actorId,
                transition.reason(),
                nowFrom(after),
                traceId
        );
    }

    private Instant nowFrom(InterviewState state) {
        return state.updatedAt();
    }

    private <T> T translate(Rule<T> rule) {
        try {
            return rule.apply();
        } catch (InterviewRuleException exception) {
            throw switch (exception.violation()) {
                case DETAILS_INVALID, DECLINE_REASON_INVALID ->
                        InterviewException.validationFailed();
                case VERSION_CONFLICT ->
                        InterviewException.versionConflict();
                case TIME_CONFLICT -> InterviewException.timeConflict();
                default -> InterviewException.stateConflict();
            };
        }
    }

    private void requireApplicant(long applicantId) {
        if (applicantId <= 0) {
            throw AuthorizationException.forbidden();
        }
    }

    private void requirePositive(long value) {
        if (value <= 0) {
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
