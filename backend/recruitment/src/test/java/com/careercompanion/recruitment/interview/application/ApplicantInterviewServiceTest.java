package com.careercompanion.recruitment.interview.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.interview.domain.InterviewMethod;
import com.careercompanion.recruitment.interview.domain.InterviewResponse;
import com.careercompanion.recruitment.interview.domain.InterviewStatus;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EventWrite;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.InterviewRow;
import com.careercompanion.recruitment.notification.application.NotificationWriter;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicantInterviewServiceTest {

    private static final long APPLICANT_ID = 1901L;
    private static final long INTERVIEW_ID = 5901L;
    private static final Instant NOW =
            Instant.parse("2026-07-28T01:00:00Z");

    @Test
    void confirmsWithOwnerVersionEventAndEnterpriseNotification() {
        InterviewMapper mapper = mock(InterviewMapper.class);
        NotificationWriter notifications = mock(NotificationWriter.class);
        ApplicantInterviewService service = service(mapper, notifications);
        InterviewRow before = row(
                InterviewStatus.SCHEDULED,
                InterviewResponse.PENDING,
                0
        );
        InterviewRow after = row(
                InterviewStatus.SCHEDULED,
                InterviewResponse.CONFIRMED,
                1
        );
        when(mapper.findOwnedByApplicantForUpdate(
                APPLICANT_ID,
                INTERVIEW_ID
        )).thenReturn(before);
        when(mapper.transition(any())).thenReturn(1);
        doAnswer(invocation -> {
            EventWrite event = invocation.getArgument(0);
            event.setId(6901L);
            return 1;
        }).when(mapper).insertEvent(any());
        when(mapper.findOwnedByApplicant(APPLICANT_ID, INTERVIEW_ID))
                .thenReturn(after);
        when(mapper.findTimeline(INTERVIEW_ID)).thenReturn(List.of());

        InterviewViews.Detail result = service.respond(
                APPLICANT_ID,
                INTERVIEW_ID,
                InterviewResponse.CONFIRMED,
                0,
                null,
                false,
                "task-0029-unit"
        );

        assertThat(result.applicantResponse())
                .isEqualTo(InterviewResponse.CONFIRMED);
        verify(notifications).interview(
                any(),
                any(Long.class),
                any(Long.class),
                any(Long.class),
                any(Long.class),
                any(Long.class),
                any(String.class),
                any(Boolean.class),
                any(Instant.class)
        );
    }

    @Test
    void rejectsReasonOnConfirmAndMapsConditionalLoserToVersionConflict() {
        InterviewMapper mapper = mock(InterviewMapper.class);
        NotificationWriter notifications = mock(NotificationWriter.class);
        ApplicantInterviewService service = service(mapper, notifications);

        assertCode(() -> service.respond(
                APPLICANT_ID,
                INTERVIEW_ID,
                InterviewResponse.CONFIRMED,
                0,
                null,
                true,
                "task-0029-unit"
        ), "INTERVIEW_VALIDATION_FAILED");

        when(mapper.findOwnedByApplicantForUpdate(
                APPLICANT_ID,
                INTERVIEW_ID
        )).thenReturn(row(
                InterviewStatus.SCHEDULED,
                InterviewResponse.PENDING,
                0
        ));
        when(mapper.transition(any())).thenReturn(0);
        assertCode(() -> service.respond(
                APPLICANT_ID,
                INTERVIEW_ID,
                InterviewResponse.CONFIRMED,
                0,
                null,
                false,
                "task-0029-unit"
        ), "INTERVIEW_VERSION_CONFLICT");
        verify(mapper, never()).insertEvent(any());
        verify(notifications, never()).interview(
                any(),
                any(Long.class),
                any(Long.class),
                any(Long.class),
                any(Long.class),
                any(Long.class),
                any(String.class),
                any(Boolean.class),
                any(Instant.class)
        );
    }

    private ApplicantInterviewService service(
            InterviewMapper mapper,
            NotificationWriter notifications
    ) {
        return new ApplicantInterviewService(
                mapper,
                notifications,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    private InterviewRow row(
            InterviewStatus status,
            InterviewResponse response,
            long version
    ) {
        return new InterviewRow(
                INTERVIEW_ID,
                4901L,
                APPLICANT_ID,
                "Candidate",
                "13800000000",
                "candidate@example.test",
                "Backend Engineer",
                2901L,
                "Example Company",
                3901L,
                "Java Engineer",
                1,
                InterviewMethod.ONLINE,
                Instant.parse("2026-07-29T02:00:00Z"),
                60,
                "meeting",
                null,
                status,
                response,
                version,
                null,
                NOW.minusSeconds(60),
                NOW.minusSeconds(60)
        );
    }

    private void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting(throwable -> ((ApiException) throwable).code())
                .isEqualTo(code);
    }
}
