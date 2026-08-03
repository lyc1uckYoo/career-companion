package com.careercompanion.recruitment.account.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class AccountAuxiliaryException extends ApiException {

    private AccountAuxiliaryException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static AccountAuxiliaryException validation() {
        return new AccountAuxiliaryException(
                HttpStatus.BAD_REQUEST,
                "ACCOUNT_VALIDATION_FAILED",
                "Account request is invalid"
        );
    }

    public static AccountAuxiliaryException usernameExists() {
        return new AccountAuxiliaryException(
                HttpStatus.CONFLICT,
                "ACCOUNT_USERNAME_EXISTS",
                "Username is already in use"
        );
    }

    public static AccountAuxiliaryException contactExists() {
        return new AccountAuxiliaryException(
                HttpStatus.CONFLICT,
                "ACCOUNT_CONTACT_EXISTS",
                "Contact is already in use"
        );
    }

    public static AccountAuxiliaryException contactRequired() {
        return new AccountAuxiliaryException(
                HttpStatus.CONFLICT,
                "ACCOUNT_CONTACT_REQUIRED",
                "A phone number or email address is required"
        );
    }

    public static AccountAuxiliaryException verificationRateLimited() {
        return new AccountAuxiliaryException(
                HttpStatus.TOO_MANY_REQUESTS,
                "VERIFICATION_RATE_LIMITED",
                "Verification attempts are temporarily limited"
        );
    }

    public static AccountAuxiliaryException verificationInvalid() {
        return new AccountAuxiliaryException(
                HttpStatus.BAD_REQUEST,
                "VERIFICATION_CODE_INVALID",
                "Verification code is invalid"
        );
    }

    public static AccountAuxiliaryException verificationExpired() {
        return new AccountAuxiliaryException(
                HttpStatus.BAD_REQUEST,
                "VERIFICATION_CODE_EXPIRED",
                "Verification code has expired"
        );
    }

    public static AccountAuxiliaryException deliveryUnavailable() {
        return new AccountAuxiliaryException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "VERIFICATION_DELIVERY_UNAVAILABLE",
                "Verification delivery is unavailable"
        );
    }

    public static AccountAuxiliaryException verificationUnavailable() {
        return new AccountAuxiliaryException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "VERIFICATION_SERVICE_UNAVAILABLE",
                "Verification service is unavailable"
        );
    }

    public static AccountAuxiliaryException currentPasswordInvalid() {
        return new AccountAuxiliaryException(
                HttpStatus.BAD_REQUEST,
                "PASSWORD_CURRENT_INVALID",
                "Current password is invalid"
        );
    }

    public static AccountAuxiliaryException passwordReuse() {
        return new AccountAuxiliaryException(
                HttpStatus.CONFLICT,
                "PASSWORD_REUSE_FORBIDDEN",
                "New password must differ from the current password"
        );
    }

    public static AccountAuxiliaryException resetTicketInvalid() {
        return new AccountAuxiliaryException(
                HttpStatus.BAD_REQUEST,
                "PASSWORD_RESET_TICKET_INVALID",
                "Password reset ticket is invalid"
        );
    }

    public static AccountAuxiliaryException accountNotFound() {
        return new AccountAuxiliaryException(
                HttpStatus.NOT_FOUND,
                "ACCOUNT_NOT_FOUND",
                "Account was not found"
        );
    }

    public static AccountAuxiliaryException accountVersionConflict() {
        return new AccountAuxiliaryException(
                HttpStatus.CONFLICT,
                "ACCOUNT_VERSION_CONFLICT",
                "Account version is stale"
        );
    }

    public static AccountAuxiliaryException selfDisableForbidden() {
        return new AccountAuxiliaryException(
                HttpStatus.CONFLICT,
                "ACCOUNT_SELF_DISABLE_FORBIDDEN",
                "The current administrator cannot disable itself"
        );
    }

    public static AccountAuxiliaryException lastSuperAdmin() {
        return new AccountAuxiliaryException(
                HttpStatus.CONFLICT,
                "LAST_ACTIVE_SUPER_ADMIN_REQUIRED",
                "At least one active super administrator is required"
        );
    }

    public static AccountAuxiliaryException concurrentConflict() {
        return new AccountAuxiliaryException(
                HttpStatus.CONFLICT,
                "ACCOUNT_CONCURRENT_CONFLICT",
                "Concurrent account update could not be completed"
        );
    }
}
