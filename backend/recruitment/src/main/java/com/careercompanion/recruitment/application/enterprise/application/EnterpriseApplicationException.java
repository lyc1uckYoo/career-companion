package com.careercompanion.recruitment.application.enterprise.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class EnterpriseApplicationException extends ApiException {

    private EnterpriseApplicationException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static EnterpriseApplicationException validationFailed() {
        return new EnterpriseApplicationException(
                HttpStatus.BAD_REQUEST,
                "APPLICATION_VALIDATION_FAILED",
                "Application request is invalid"
        );
    }

    public static EnterpriseApplicationException rejectionReasonRequired() {
        return new EnterpriseApplicationException(
                HttpStatus.BAD_REQUEST,
                "APPLICATION_REJECTION_REASON_REQUIRED",
                "A rejection reason between 2 and 500 characters is required"
        );
    }

    public static EnterpriseApplicationException notFound() {
        return new EnterpriseApplicationException(
                HttpStatus.NOT_FOUND,
                "APPLICATION_NOT_FOUND",
                "Application was not found"
        );
    }

    public static EnterpriseApplicationException versionConflict() {
        return conflict(
                "APPLICATION_VERSION_CONFLICT",
                "Application was changed by another request"
        );
    }

    public static EnterpriseApplicationException stateConflict() {
        return conflict(
                "APPLICATION_STATE_CONFLICT",
                "Application state does not allow this operation"
        );
    }

    private static EnterpriseApplicationException conflict(
            String code,
            String message
    ) {
        return new EnterpriseApplicationException(
                HttpStatus.CONFLICT,
                code,
                message
        );
    }
}
