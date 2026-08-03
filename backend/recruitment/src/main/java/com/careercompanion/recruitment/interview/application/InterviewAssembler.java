package com.careercompanion.recruitment.interview.application;

import com.careercompanion.recruitment.interview.domain.InterviewDetails;
import com.careercompanion.recruitment.interview.domain.InterviewState;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.EventRow;
import com.careercompanion.recruitment.interview.persistence.InterviewMapper.InterviewRow;

final class InterviewAssembler {

    private InterviewAssembler() {
    }

    static InterviewState state(InterviewRow row) {
        return new InterviewState(
                row.status(),
                row.applicantResponse(),
                row.version(),
                new InterviewDetails(
                        row.scheduledStartAt(),
                        row.durationMinutes(),
                        row.method(),
                        row.locationDetails(),
                        row.enterpriseNote()
                ),
                row.createdAt(),
                row.updatedAt(),
                row.terminalAt()
        );
    }

    static InterviewViews.Summary summary(InterviewRow row) {
        return new InterviewViews.Summary(
                row.id(),
                row.applicationId(),
                row.applicantId(),
                row.applicantName(),
                row.jobId(),
                row.jobTitle(),
                row.companyId(),
                row.companyName(),
                row.roundNo(),
                InterviewTimeCodec.format(row.scheduledStartAt()),
                row.durationMinutes(),
                row.method(),
                row.locationDetails(),
                row.status(),
                row.applicantResponse(),
                row.version(),
                InterviewTimeCodec.format(row.createdAt()),
                InterviewTimeCodec.format(row.updatedAt()),
                InterviewTimeCodec.format(row.terminalAt())
        );
    }

    static InterviewViews.Detail detail(
            InterviewMapper mapper,
            InterviewRow row
    ) {
        return new InterviewViews.Detail(
                row.id(),
                row.applicationId(),
                row.applicantId(),
                row.applicantName(),
                row.jobId(),
                row.jobTitle(),
                row.companyId(),
                row.companyName(),
                row.roundNo(),
                InterviewTimeCodec.format(row.scheduledStartAt()),
                row.durationMinutes(),
                row.method(),
                row.locationDetails(),
                row.status(),
                row.applicantResponse(),
                row.version(),
                InterviewTimeCodec.format(row.createdAt()),
                InterviewTimeCodec.format(row.updatedAt()),
                InterviewTimeCodec.format(row.terminalAt()),
                row.applicantPhone(),
                row.applicantEmail(),
                row.targetPosition(),
                row.enterpriseNote(),
                mapper.findTimeline(row.id()).stream()
                        .map(InterviewAssembler::event)
                        .toList()
        );
    }

    private static InterviewViews.Event event(EventRow row) {
        return new InterviewViews.Event(
                row.id(),
                row.action(),
                row.beforeStatus(),
                row.afterStatus(),
                row.beforeResponse(),
                row.afterResponse(),
                row.beforeVersion(),
                row.afterVersion(),
                InterviewTimeCodec.format(row.scheduledStartAt()),
                row.durationMinutes(),
                row.method(),
                row.locationDetails(),
                row.enterpriseNote(),
                row.actorType(),
                row.reason(),
                InterviewTimeCodec.format(row.occurredAt())
        );
    }
}
