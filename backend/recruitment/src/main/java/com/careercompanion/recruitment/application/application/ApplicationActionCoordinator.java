package com.careercompanion.recruitment.application.application;

import com.careercompanion.recruitment.application.domain.ApplicationAction;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.interview.application.InterviewAutoCancelCoordinator;
import com.careercompanion.recruitment.interview.domain.InterviewAutoCancelReason;
import com.careercompanion.recruitment.notification.application.NotificationWriter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@Profile("identity")
public class ApplicationActionCoordinator {

    private final NotificationWriter notifications;
    private final InterviewAutoCancelCoordinator autoCancels;

    public ApplicationActionCoordinator(
            NotificationWriter notifications,
            InterviewAutoCancelCoordinator autoCancels
    ) {
        this.notifications = notifications;
        this.autoCancels = autoCancels;
    }

    public void afterAction(
            ApplicationAction action,
            ApplicationStatus beforeStatus,
            long eventId,
            long sourceVersion,
            long applicationId,
            long applicantId,
            long companyId,
            String jobTitle,
            Instant occurredAt,
            String traceId
    ) {
        notifications.application(
                action,
                eventId,
                sourceVersion,
                applicationId,
                applicantId,
                companyId,
                jobTitle,
                occurredAt
        );
        if (beforeStatus != ApplicationStatus.INTERVIEW) {
            return;
        }
        InterviewAutoCancelReason reason = switch (action) {
            case MAKE_OFFER -> InterviewAutoCancelReason.OFFERED;
            case REJECT -> InterviewAutoCancelReason.REJECTED;
            case WITHDRAW -> InterviewAutoCancelReason.WITHDRAWN;
            default -> null;
        };
        if (reason != null) {
            autoCancels.cancelScheduled(
                    applicationId,
                    reason,
                    occurredAt,
                    traceId
            );
        }
    }
}
