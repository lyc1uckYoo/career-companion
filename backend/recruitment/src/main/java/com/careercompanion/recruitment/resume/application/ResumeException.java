package com.careercompanion.recruitment.resume.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class ResumeException extends ApiException {

    private ResumeException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static ResumeException notFound() {
        return new ResumeException(
                HttpStatus.NOT_FOUND,
                "RESUME_NOT_FOUND",
                "Resume was not found"
        );
    }

    public static ResumeException versionConflict() {
        return new ResumeException(
                HttpStatus.CONFLICT,
                "RESUME_VERSION_CONFLICT",
                "Resume was changed by another request"
        );
    }

    public static ResumeException invalidTransition() {
        return new ResumeException(
                HttpStatus.CONFLICT,
                "RESUME_STATUS_TRANSITION_INVALID",
                "Resume status transition is not allowed"
        );
    }

    public static ResumeException defaultRequiresActive() {
        return new ResumeException(
                HttpStatus.CONFLICT,
                "RESUME_DEFAULT_REQUIRES_ACTIVE",
                "Only an active resume can be the default"
        );
    }

    public static ResumeException defaultStatusConflict() {
        return new ResumeException(
                HttpStatus.CONFLICT,
                "RESUME_DEFAULT_STATUS_CONFLICT",
                "The default resume must remain active"
        );
    }

    public static ResumeException validation(String message) {
        return new ResumeException(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                message
        );
    }
}
