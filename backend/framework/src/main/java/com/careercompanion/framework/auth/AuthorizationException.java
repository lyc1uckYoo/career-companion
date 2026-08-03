package com.careercompanion.framework.auth;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public class AuthorizationException extends ApiException {

    private AuthorizationException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static AuthorizationException authenticationRequired() {
        return new AuthorizationException(
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED",
                "Authentication is required"
        );
    }

    public static AuthorizationException forbidden() {
        return new AuthorizationException(
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN",
                "The current principal does not have the required permission"
        );
    }
}
