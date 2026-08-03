package com.careercompanion.recruitment.application.application;

import com.careercompanion.recruitment.application.domain.ApplicationAction;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.interview.application.InterviewAutoCancelCoordinator;
import com.careercompanion.recruitment.interview.domain.InterviewAutoCancelReason;
import com.careercompanion.recruitment.notification.application.NotificationWriter;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ApplicationActionCoordinatorTest {

    private static final Instant NOW =
            Instant.parse("2026-07-28T01:00:00Z");

    @Test
    void mapsOnlyInterviewTerminalActionsToAutoCancelReasons() {
        NotificationWriter notifications = mock(NotificationWriter.class);
        InterviewAutoCancelCoordinator autoCancels =
                mock(InterviewAutoCancelCoordinator.class);
        ApplicationActionCoordinator coordinator =
                new ApplicationActionCoordinator(
                        notifications,
                        autoCancels
                );

        coordinator.afterAction(
                ApplicationAction.MAKE_OFFER,
                ApplicationStatus.INTERVIEW,
                701L,
                3,
                4901L,
                1901L,
                2901L,
                "Java Engineer",
                NOW,
                "task-0029-unit"
        );

        verify(autoCancels).cancelScheduled(
                4901L,
                InterviewAutoCancelReason.OFFERED,
                NOW,
                "task-0029-unit"
        );
        verify(notifications).application(
                ApplicationAction.MAKE_OFFER,
                701L,
                3,
                4901L,
                1901L,
                2901L,
                "Java Engineer",
                NOW
        );
    }

    @Test
    void nonInterviewRejectDoesNotAutoCancel() {
        NotificationWriter notifications = mock(NotificationWriter.class);
        InterviewAutoCancelCoordinator autoCancels =
                mock(InterviewAutoCancelCoordinator.class);
        ApplicationActionCoordinator coordinator =
                new ApplicationActionCoordinator(
                        notifications,
                        autoCancels
                );

        coordinator.afterAction(
                ApplicationAction.REJECT,
                ApplicationStatus.SCREENING,
                702L,
                2,
                4902L,
                1902L,
                2901L,
                "Java Engineer",
                NOW,
                "task-0029-unit"
        );

        verify(autoCancels, never()).cancelScheduled(
                4902L,
                InterviewAutoCancelReason.REJECTED,
                NOW,
                "task-0029-unit"
        );
    }
}
