package com.careercompanion.recruitment.job.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class EnterpriseJobException extends ApiException {

    private EnterpriseJobException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static EnterpriseJobException validationFailed() {
        return new EnterpriseJobException(
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED",
                "Job request is invalid"
        );
    }

    public static EnterpriseJobException expirationInvalid() {
        return new EnterpriseJobException(
                HttpStatus.BAD_REQUEST,
                "JOB_EXPIRATION_INVALID",
                "Job expiration must be null or in the future"
        );
    }

    public static EnterpriseJobException notFound() {
        return new EnterpriseJobException(
                HttpStatus.NOT_FOUND,
                "JOB_NOT_FOUND",
                "Job was not found"
        );
    }

    public static EnterpriseJobException versionConflict() {
        return conflict(
                "JOB_VERSION_CONFLICT",
                "Job was changed by another request"
        );
    }

    public static EnterpriseJobException stateConflict() {
        return conflict(
                "JOB_STATE_CONFLICT",
                "Job state does not allow this operation"
        );
    }

    public static EnterpriseJobException reviewChangeRequired() {
        return conflict(
                "JOB_REVIEW_CHANGE_REQUIRED",
                "Rejected job content must change before resubmission"
        );
    }

    public static EnterpriseJobException reviewVersionConflict() {
        return conflict(
                "JOB_REVIEW_VERSION_CONFLICT",
                "Submitted job content version is stale"
        );
    }

    public static EnterpriseJobException approvedContentRequired() {
        return conflict(
                "JOB_APPROVED_CONTENT_REQUIRED",
                "Only unchanged approved content can be republished"
        );
    }

    public static EnterpriseJobException companyNotApproved() {
        return conflict(
                "JOB_COMPANY_NOT_APPROVED",
                "Company is not approved"
        );
    }

    public static EnterpriseJobException enterpriseAccountInactive() {
        return conflict(
                "JOB_ENTERPRISE_ACCOUNT_INACTIVE",
                "Enterprise account is not active"
        );
    }

    private static EnterpriseJobException conflict(
            String code,
            String message
    ) {
        return new EnterpriseJobException(HttpStatus.CONFLICT, code, message);
    }
}
