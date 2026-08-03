package com.careercompanion.recruitment.enterprise.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class EnterpriseProfileException extends ApiException {

    private EnterpriseProfileException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static EnterpriseProfileException validationFailed() {
        return new EnterpriseProfileException(
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED",
                "Enterprise profile request is invalid"
        );
    }

    public static EnterpriseProfileException profileIncomplete() {
        return new EnterpriseProfileException(
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_REVIEW_PROFILE_INCOMPLETE",
                "Enterprise profile is incomplete"
        );
    }

    public static EnterpriseProfileException companyLinkMissing() {
        return new EnterpriseProfileException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_COMPANY_LINK_MISSING",
                "Enterprise account is not linked to a valid Company"
        );
    }

    public static EnterpriseProfileException profileVersionConflict() {
        return new EnterpriseProfileException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_PROFILE_VERSION_CONFLICT",
                "Enterprise profile was changed by another request"
        );
    }

    public static EnterpriseProfileException reviewVersionConflict() {
        return new EnterpriseProfileException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_VERSION_CONFLICT",
                "Enterprise review version is stale"
        );
    }

    public static EnterpriseProfileException reviewInProgress() {
        return new EnterpriseProfileException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_IN_PROGRESS",
                "Enterprise profile is currently under review"
        );
    }

    public static EnterpriseProfileException reviewChangeRequired() {
        return new EnterpriseProfileException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_CHANGE_REQUIRED",
                "Enterprise profile must change before resubmission"
        );
    }

    public static EnterpriseProfileException reviewStateConflict() {
        return new EnterpriseProfileException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_STATE_CONFLICT",
                "Enterprise review state does not allow this operation"
        );
    }

    public static EnterpriseProfileException accountDisabled() {
        return new EnterpriseProfileException(
                HttpStatus.CONFLICT,
                "ENTERPRISE_ACCOUNT_DISABLED",
                "Enterprise account is disabled"
        );
    }
}
