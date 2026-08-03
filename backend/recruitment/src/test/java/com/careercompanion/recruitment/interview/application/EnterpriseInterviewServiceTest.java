package com.careercompanion.recruitment.interview.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.interview.domain.InterviewAction;
import com.careercompanion.recruitment.interview.domain.InterviewMethod;
import com.careercompanion.recruitment.interview.domain.InterviewResponse;
import com.careercompanion.recruitment.interview.domain.InterviewStatus;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.ApplicationRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EnterpriseContextRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EventWrite;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EnterpriseInterviewStatsRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.InterviewRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.InterviewWrite;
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

class EnterpriseInterviewServiceTest {

    private static final long ENTERPRISE_ID = 2911L;
    private static final long COMPANY_ID = 2901L;
    private static final long APPLICANT_ID = 1901L;
    private static final long APPLICATION_ID = 4901L;
    private static final long INTERVIEW_ID = 5901L;
    private static final long JOB_ID = 3901L;
    private static final Instant NOW =
            Instant.parse("2026-07-28T01:00:00Z");

    @Test
    void returnsOwnedInterviewStatsUsingShanghaiBoundaries() {
        InterviewMapper mapper = mock(InterviewMapper.class);
        NotificationWriter notifications = mock(NotificationWriter.class);
        EnterpriseInterviewService service = service(mapper, notifications);
        Instant todayStart = Instant.parse("2026-07-27T16:00:00Z");
        Instant tomorrowStart = Instant.parse("2026-07-28T16:00:00Z");
        Instant sevenDaysEnd = Instant.parse("2026-08-03T16:00:00Z");
        when(mapper.findEnterpriseContext(ENTERPRISE_ID))
                .thenReturn(context(
                        EnterpriseAccountStatus.ACTIVE,
                        CompanyReviewStatus.APPROVED
                ));
        when(mapper.enterpriseStats(
                COMPANY_ID,
                todayStart,
                tomorrowStart,
                sevenDaysEnd
        )).thenReturn(new EnterpriseInterviewStatsRow(2, 5, 8, 1));

        InterviewViews.EnterpriseStats result = service.stats(ENTERPRISE_ID);

        assertThat(result).isEqualTo(
                new InterviewViews.EnterpriseStats(2, 5, 8, 1)
        );
        verify(mapper).enterpriseStats(
                COMPANY_ID,
                todayStart,
                tomorrowStart,
                sevenDaysEnd
        );
    }

    @Test
    void schedulesRootEventAndUserNotificationAtomically() {
        InterviewMapper mapper = mock(InterviewMapper.class);
        NotificationWriter notifications = mock(NotificationWriter.class);
        EnterpriseInterviewService service = service(mapper, notifications);
        when(mapper.findEnterpriseContextForUpdate(ENTERPRISE_ID))
                .thenReturn(context(
                        EnterpriseAccountStatus.ACTIVE,
                        CompanyReviewStatus.APPROVED
                ));
        when(mapper.findApplicationForSchedule(
                COMPANY_ID,
                APPLICATION_ID
        )).thenReturn(application(ApplicationStatus.INTERVIEW));
        when(mapper.findMaxRound(APPLICATION_ID)).thenReturn(2);
        doAnswer(invocation -> {
            InterviewWrite row = invocation.getArgument(0);
            row.setId(INTERVIEW_ID);
            return 1;
        }).when(mapper).insertInterview(any());
        doAnswer(invocation -> {
            EventWrite row = invocation.getArgument(0);
            row.setId(6901L);
            return 1;
        }).when(mapper).insertEvent(any());
        when(mapper.findOwnedByCompany(COMPANY_ID, INTERVIEW_ID))
                .thenReturn(row(
                        InterviewStatus.SCHEDULED,
                        InterviewResponse.PENDING,
                        0
                ));
        when(mapper.findTimeline(INTERVIEW_ID)).thenReturn(List.of());

        InterviewViews.Detail result = service.schedule(
                ENTERPRISE_ID,
                APPLICATION_ID,
                "2026-07-29T10:00:00.123456+08:00",
                null,
                InterviewMethod.ONLINE,
                "meeting-001",
                "请提前准备项目介绍",
                "task-0029-unit"
        );

        assertThat(result.roundNo()).isEqualTo(3);
        assertThat(result.scheduledStartAt())
                .isEqualTo("2026-07-29T10:00:00.123+08:00");
        verify(notifications).interview(
                InterviewAction.SCHEDULE,
                6901L,
                0,
                INTERVIEW_ID,
                APPLICANT_ID,
                COMPANY_ID,
                "Java Engineer",
                false,
                NOW
        );
    }

    @Test
    void rejectsApplicationStateAndExistingActiveSchedule() {
        InterviewMapper mapper = mock(InterviewMapper.class);
        NotificationWriter notifications = mock(NotificationWriter.class);
        EnterpriseInterviewService service = service(mapper, notifications);
        when(mapper.findEnterpriseContextForUpdate(ENTERPRISE_ID))
                .thenReturn(context(
                        EnterpriseAccountStatus.ACTIVE,
                        CompanyReviewStatus.APPROVED
                ));
        when(mapper.findApplicationForSchedule(
                COMPANY_ID,
                APPLICATION_ID
        )).thenReturn(application(ApplicationStatus.SCREENING));

        assertCode(() -> service.schedule(
                ENTERPRISE_ID,
                APPLICATION_ID,
                "2026-07-29T10:00:00+08:00",
                60,
                InterviewMethod.ONLINE,
                "meeting",
                null,
                "task-0029-unit"
        ), "INTERVIEW_APPLICATION_STATE_CONFLICT");

        when(mapper.findApplicationForSchedule(
                COMPANY_ID,
                APPLICATION_ID
        )).thenReturn(application(ApplicationStatus.INTERVIEW));
        when(mapper.findActiveByApplication(APPLICATION_ID))
                .thenReturn(row(
                        InterviewStatus.SCHEDULED,
                        InterviewResponse.PENDING,
                        0
                ));
        assertCode(() -> service.schedule(
                ENTERPRISE_ID,
                APPLICATION_ID,
                "2026-07-29T10:00:00+08:00",
                60,
                InterviewMethod.ONLINE,
                "meeting",
                null,
                "task-0029-unit"
        ), "INTERVIEW_ACTIVE_SCHEDULE_EXISTS");
        verify(mapper, never()).insertInterview(any());
    }

    @Test
    void historicalParticipantCanReadWithoutApprovedWriteQualification() {
        InterviewMapper mapper = mock(InterviewMapper.class);
        NotificationWriter notifications = mock(NotificationWriter.class);
        EnterpriseInterviewService service = service(mapper, notifications);
        when(mapper.findEnterpriseContext(ENTERPRISE_ID)).thenReturn(context(
                EnterpriseAccountStatus.PENDING_REVIEW,
                CompanyReviewStatus.REJECTED
        ));
        when(mapper.findOwnedByCompany(COMPANY_ID, INTERVIEW_ID))
                .thenReturn(row(
                        InterviewStatus.CANCELLED,
                        InterviewResponse.PENDING,
                        1
                ));
        when(mapper.findTimeline(INTERVIEW_ID)).thenReturn(List.of());

        assertThat(service.get(ENTERPRISE_ID, INTERVIEW_ID).id())
                .isEqualTo(INTERVIEW_ID);
    }

    private EnterpriseInterviewService service(
            InterviewMapper mapper,
            NotificationWriter notifications
    ) {
        return new EnterpriseInterviewService(
                mapper,
                notifications,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    private EnterpriseContextRow context(
            EnterpriseAccountStatus accountStatus,
            CompanyReviewStatus reviewStatus
    ) {
        return new EnterpriseContextRow(
                ENTERPRISE_ID,
                COMPANY_ID,
                accountStatus,
                reviewStatus
        );
    }

    private ApplicationRow application(ApplicationStatus status) {
        return new ApplicationRow(
                APPLICATION_ID,
                APPLICANT_ID,
                COMPANY_ID,
                JOB_ID,
                "Java Engineer",
                "Example Company",
                status,
                2
        );
    }

    private InterviewRow row(
            InterviewStatus status,
            InterviewResponse response,
            long version
    ) {
        Instant terminalAt = status == InterviewStatus.SCHEDULED
                ? null
                : NOW;
        return new InterviewRow(
                INTERVIEW_ID,
                APPLICATION_ID,
                APPLICANT_ID,
                "Candidate",
                "13800000000",
                "candidate@example.test",
                "Backend Engineer",
                COMPANY_ID,
                "Example Company",
                JOB_ID,
                "Java Engineer",
                3,
                InterviewMethod.ONLINE,
                Instant.parse("2026-07-29T02:00:00.123Z"),
                60,
                "meeting-001",
                "请提前准备项目介绍",
                status,
                response,
                version,
                terminalAt,
                NOW,
                NOW
        );
    }

    private void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting(throwable -> ((ApiException) throwable).code())
                .isEqualTo(code);
    }
}
