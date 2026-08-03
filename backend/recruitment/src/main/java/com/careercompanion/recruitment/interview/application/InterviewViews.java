package com.careercompanion.recruitment.interview.application;

import com.careercompanion.recruitment.interview.domain.InterviewAction;
import com.careercompanion.recruitment.interview.domain.InterviewActorType;
import com.careercompanion.recruitment.interview.domain.InterviewMethod;
import com.careercompanion.recruitment.interview.domain.InterviewResponse;
import com.careercompanion.recruitment.interview.domain.InterviewStatus;

import java.util.List;

public final class InterviewViews {

    private InterviewViews() {
    }

    public record Summary(
            long id,
            long applicationId,
            long applicantId,
            String applicantName,
            long jobId,
            String jobTitle,
            long companyId,
            String companyName,
            int roundNo,
            String scheduledStartAt,
            int durationMinutes,
            InterviewMethod method,
            String locationDetails,
            InterviewStatus status,
            InterviewResponse applicantResponse,
            long version,
            String createdAt,
            String updatedAt,
            String terminalAt
    ) {
    }

    public record Detail(
            long id,
            long applicationId,
            long applicantId,
            String applicantName,
            long jobId,
            String jobTitle,
            long companyId,
            String companyName,
            int roundNo,
            String scheduledStartAt,
            int durationMinutes,
            InterviewMethod method,
            String locationDetails,
            InterviewStatus status,
            InterviewResponse applicantResponse,
            long version,
            String createdAt,
            String updatedAt,
            String terminalAt,
            String applicantPhone,
            String applicantEmail,
            String targetPosition,
            String enterpriseNote,
            List<Event> timeline
    ) {
        public Detail {
            timeline = List.copyOf(timeline);
        }
    }

    public record Event(
            long id,
            InterviewAction action,
            InterviewStatus beforeStatus,
            InterviewStatus afterStatus,
            InterviewResponse beforeResponse,
            InterviewResponse afterResponse,
            Long beforeVersion,
            long afterVersion,
            String scheduledStartAt,
            int durationMinutes,
            InterviewMethod method,
            String locationDetails,
            String enterpriseNote,
            InterviewActorType actorType,
            String reason,
            String occurredAt
    ) {
    }

    public record Page(
            List<Summary> items,
            int page,
            int size,
            long total
    ) {
        public Page {
            items = List.copyOf(items);
        }
    }

    public record EnterpriseStats(
            long todayCount,
            long upcoming7DaysCount,
            long finishedCount,
            long cancelledCount
    ) {
    }
}
