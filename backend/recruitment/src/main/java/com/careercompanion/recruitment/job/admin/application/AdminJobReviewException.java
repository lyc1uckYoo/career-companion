package com.careercompanion.recruitment.job.admin.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class AdminJobReviewException extends ApiException {

    private AdminJobReviewException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static AdminJobReviewException validationFailed() {
        return new AdminJobReviewException(
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED",
                "Job review request is invalid"
        );
    }

    public static AdminJobReviewException decisionInvalid() {
        return new AdminJobReviewException(
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED",
                "Job review decision is invalid"
        );
    }

    public static AdminJobReviewException reasonRequired() {
        return new AdminJobReviewException(
                HttpStatus.BAD_REQUEST,
                "JOB_REVIEW_REASON_REQUIRED",
                "Job rejection reason is required"
        );
    }

    public static AdminJobReviewException notFound() {
        return new AdminJobReviewException(
                HttpStatus.NOT_FOUND,
                "JOB_NOT_FOUND",
                "Job was not found"
        );
    }

    public static AdminJobReviewException versionConflict() {
        return conflict(
                "JOB_VERSION_CONFLICT",
                "Job was changed by another request"
        );
    }

    public static AdminJobReviewException stateConflict() {
        return conflict(
                "JOB_STATE_CONFLICT",
                "Job state does not allow this operation"
        );
    }

    public static AdminJobReviewException reviewVersionConflict() {
        return conflict(
                "JOB_REVIEW_VERSION_CONFLICT",
                "Submitted job content version is stale"
        );
    }

    public static AdminJobReviewException reviewExpirationConflict() {
        return conflict(
                "JOB_REVIEW_EXPIRATION_CONFLICT",
                "Submitted job has expired and cannot be approved"
        );
    }

    public static AdminJobReviewException companyNotApproved() {
        return conflict(
                "JOB_COMPANY_NOT_APPROVED",
                "Company is not approved"
        );
    }

    public static AdminJobReviewException enterpriseAccountInactive() {
        return conflict(
                "JOB_ENTERPRISE_ACCOUNT_INACTIVE",
                "Enterprise account is not active"
        );
    }

    private static AdminJobReviewException conflict(
            String code,
            String message
    ) {
        return new AdminJobReviewException(HttpStatus.CONFLICT, code, message);
    }
}
