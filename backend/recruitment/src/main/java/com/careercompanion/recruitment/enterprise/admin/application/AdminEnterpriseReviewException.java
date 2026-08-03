package com.careercompanion.recruitment.enterprise.admin.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class AdminEnterpriseReviewException extends ApiException {

    private AdminEnterpriseReviewException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static AdminEnterpriseReviewException validationFailed() {
        return new AdminEnterpriseReviewException(
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED",
                "Enterprise review request is invalid"
        );
    }

    public static AdminEnterpriseReviewException decisionInvalid() {
        return new AdminEnterpriseReviewException(
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_REVIEW_DECISION_INVALID",
                "Enterprise review decision is invalid"
        );
    }

    public static AdminEnterpriseReviewException reasonRequired() {
        return new AdminEnterpriseReviewException(
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_REVIEW_REASON_REQUIRED",
                "Enterprise review reason is invalid"
        );
    }

    public static AdminEnterpriseReviewException companyNotFound() {
        return new AdminEnterpriseReviewException(
                HttpStatus.NOT_FOUND,
                "ENTERPRISE_COMPANY_NOT_FOUND",
                "Enterprise Company was not found"
        );
    }

    public static AdminEnterpriseReviewException versionConflict() {
        return new AdminEnterpriseReviewException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_VERSION_CONFLICT",
                "Enterprise review version is stale"
        );
    }

    public static AdminEnterpriseReviewException stateConflict() {
        return new AdminEnterpriseReviewException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_STATE_CONFLICT",
                "Enterprise review state does not allow this decision"
        );
    }

    public static AdminEnterpriseReviewException accountDisabled() {
        return new AdminEnterpriseReviewException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_ACCOUNT_DISABLED",
                "Enterprise account is disabled"
        );
    }
}
