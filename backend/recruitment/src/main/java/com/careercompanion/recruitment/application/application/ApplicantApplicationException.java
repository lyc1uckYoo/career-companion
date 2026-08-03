package com.careercompanion.recruitment.application.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class ApplicantApplicationException extends ApiException {

    private ApplicantApplicationException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static ApplicantApplicationException validationFailed() {
        return new ApplicantApplicationException(
                HttpStatus.BAD_REQUEST,
                "APPLICATION_VALIDATION_FAILED",
                "Application request is invalid"
        );
    }

    public static ApplicantApplicationException idempotencyKeyInvalid() {
        return new ApplicantApplicationException(
                HttpStatus.BAD_REQUEST,
                "APPLICATION_IDEMPOTENCY_KEY_INVALID",
                "Idempotency-Key is invalid"
        );
    }

    public static ApplicantApplicationException notFound() {
        return new ApplicantApplicationException(
                HttpStatus.NOT_FOUND,
                "APPLICATION_NOT_FOUND",
                "Application was not found"
        );
    }

    public static ApplicantApplicationException jobNotFound() {
        return new ApplicantApplicationException(
                HttpStatus.NOT_FOUND,
                "JOB_NOT_FOUND",
                "Job was not found"
        );
    }

    public static ApplicantApplicationException resumeNotFound() {
        return new ApplicantApplicationException(
                HttpStatus.NOT_FOUND,
                "RESUME_NOT_FOUND",
                "Resume was not found"
        );
    }

    public static ApplicantApplicationException resumeNotActive() {
        return conflict(
                "APPLICATION_RESUME_NOT_ACTIVE",
                "Only an active resume can be submitted"
        );
    }

    public static ApplicantApplicationException alreadyExists() {
        return conflict(
                "APPLICATION_ALREADY_EXISTS",
                "An application for this job already exists"
        );
    }

    public static ApplicantApplicationException idempotencyConflict() {
        return conflict(
                "APPLICATION_IDEMPOTENCY_CONFLICT",
                "Idempotency-Key belongs to a different request"
        );
    }

    public static ApplicantApplicationException versionConflict() {
        return conflict(
                "APPLICATION_VERSION_CONFLICT",
                "Application was changed by another request"
        );
    }

    public static ApplicantApplicationException stateConflict() {
        return conflict(
                "APPLICATION_STATE_CONFLICT",
                "Application state does not allow this operation"
        );
    }

    private static ApplicantApplicationException conflict(
            String code,
            String message
    ) {
        return new ApplicantApplicationException(
                HttpStatus.CONFLICT,
                code,
                message
        );
    }
}
