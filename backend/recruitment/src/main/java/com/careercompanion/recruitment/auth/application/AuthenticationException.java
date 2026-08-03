package com.careercompanion.recruitment.auth.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public class AuthenticationException extends ApiException {

    private AuthenticationException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static AuthenticationException invalidCredentials() {
        return new AuthenticationException(
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS",
                "Username or password is incorrect"
        );
    }

    public static AuthenticationException accountDisabled() {
        return new AuthenticationException(
                HttpStatus.FORBIDDEN,
                "AUTH_ACCOUNT_DISABLED",
                "The account is not active"
        );
    }

    public static AuthenticationException passwordResetRequired() {
        return new AuthenticationException(
                HttpStatus.FORBIDDEN,
                "AUTH_PASSWORD_RESET_REQUIRED",
                "The account password must be reset"
        );
    }
}
