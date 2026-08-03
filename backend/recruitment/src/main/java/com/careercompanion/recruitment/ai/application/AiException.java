package com.careercompanion.recruitment.ai.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class AiException extends ApiException {

    private AiException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static AiException validation() {
        return new AiException(
                HttpStatus.BAD_REQUEST,
                "AI_VALIDATION_FAILED",
                "AI request or model configuration is invalid"
        );
    }

    public static AiException modelNotFound() {
        return new AiException(
                HttpStatus.NOT_FOUND,
                "AI_MODEL_NOT_FOUND",
                "AI model configuration was not found"
        );
    }

    public static AiException modelNotConfigured() {
        return new AiException(
                HttpStatus.CONFLICT,
                "AI_MODEL_NOT_CONFIGURED",
                "No enabled AI model with an API key is configured"
        );
    }

    public static AiException unavailable() {
        return new AiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI_SERVICE_UNAVAILABLE",
                "AI service is temporarily unavailable"
        );
    }

    public static AiException busy() {
        return new AiException(
                HttpStatus.TOO_MANY_REQUESTS,
                "AI_REQUEST_BUSY",
                "AI request capacity is temporarily full"
        );
    }
}
