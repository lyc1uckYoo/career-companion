package com.careercompanion.recruitment.interview.application;

import com.careercompanion.recruitment.interview.domain.InterviewActorType;
import com.careercompanion.recruitment.interview.domain.InterviewAutoCancelReason;
import com.careercompanion.recruitment.interview.domain.InterviewRuleException;
import com.careercompanion.recruitment.interview.domain.InterviewState;
import com.careercompanion.recruitment.interview.domain.InterviewStateMachine;
import com.careercompanion.recruitment.interview.domain.InterviewTransition;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EventWrite;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.InterviewRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.TransitionWrite;
import com.careercompanion.recruitment.notification.application.NotificationWriter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@Profile("identity")
public class InterviewAutoCancelCoordinator {

    private final InterviewMapper mapper;
    private final NotificationWriter notifications;

    public InterviewAutoCancelCoordinator(
            InterviewMapper mapper,
            NotificationWriter notifications
    ) {
        this.mapper = mapper;
        this.notifications = notifications;
    }

    public void cancelScheduled(
            long applicationId,
            InterviewAutoCancelReason reason,
            Instant occurredAt,
            String traceId
    ) {
        for (InterviewRow row
                : mapper.findScheduledByApplicationForUpdate(applicationId)) {
            InterviewTransition transition;
            try {
                transition = InterviewStateMachine.autoCancel(
                        InterviewAssembler.state(row),
                        row.version(),
                        InterviewActorType.SYSTEM,
                        reason,
                        occurredAt
                );
            } catch (InterviewRuleException exception) {
                throw new IllegalStateException(
                        "Scheduled interview could not be auto-cancelled",
                        exception
                );
            }
            if (mapper.transition(write(row, transition, occurredAt)) != 1) {
                throw new IllegalStateException(
                        "Interview auto-cancel lost its version"
                );
            }
            EventWrite event = event(
                    row.id(),
                    transition,
                    traceId
            );
            if (mapper.insertEvent(event) != 1 || event.getId() == null) {
                throw new IllegalStateException(
                        "Interview auto-cancel event was not inserted"
                );
            }
            notifications.interview(
                    transition.action(),
                    event.getId(),
                    transition.after().version(),
                    row.id(),
                    row.applicantId(),
                    row.companyId(),
                    row.jobTitle(),
                    reason == InterviewAutoCancelReason.WITHDRAWN,
                    occurredAt
            );
        }
    }

    private TransitionWrite write(
            InterviewRow row,
            InterviewTransition transition,
            Instant occurredAt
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
                occurredAt
        );
    }

    private EventWrite event(
            long interviewId,
            InterviewTransition transition,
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
                InterviewActorType.SYSTEM,
                null,
                transition.reason(),
                occurredAtFrom(after),
                traceId
        );
    }

    private Instant occurredAtFrom(InterviewState state) {
        return state.updatedAt();
    }
}
