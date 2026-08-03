package com.careercompanion.recruitment.interview.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class InterviewException extends ApiException {

    private InterviewException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static InterviewException validationFailed() {
        return new InterviewException(
                HttpStatus.BAD_REQUEST,
                "INTERVIEW_VALIDATION_FAILED",
                "Interview request is invalid"
        );
    }

    public static InterviewException cancellationReasonRequired() {
        return new InterviewException(
                HttpStatus.BAD_REQUEST,
                "INTERVIEW_CANCELLATION_REASON_REQUIRED",
                "A valid cancellation reason is required"
        );
    }

    public static InterviewException notFound() {
        return new InterviewException(
                HttpStatus.NOT_FOUND,
                "INTERVIEW_NOT_FOUND",
                "Interview was not found"
        );
    }

    public static InterviewException applicationStateConflict() {
        return conflict(
                "INTERVIEW_APPLICATION_STATE_CONFLICT",
                "Application is not in the interview stage"
        );
    }

    public static InterviewException activeScheduleExists() {
        return conflict(
                "INTERVIEW_ACTIVE_SCHEDULE_EXISTS",
                "Application already has an active interview"
        );
    }

    public static InterviewException versionConflict() {
        return conflict(
                "INTERVIEW_VERSION_CONFLICT",
                "Interview was changed by another request"
        );
    }

    public static InterviewException stateConflict() {
        return conflict(
                "INTERVIEW_STATE_CONFLICT",
                "Interview state does not allow this operation"
        );
    }

    public static InterviewException timeConflict() {
        return conflict(
                "INTERVIEW_TIME_CONFLICT",
                "Interview time does not allow this operation"
        );
    }

    private static InterviewException conflict(
            String code,
            String message
    ) {
        return new InterviewException(
                HttpStatus.CONFLICT,
                code,
                message
        );
    }
}
