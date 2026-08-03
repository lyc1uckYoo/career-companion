package com.careercompanion.framework.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final System.Logger LOGGER =
            System.getLogger(GlobalExceptionHandler.class.getName());

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiErrorResponse> handleApiException(ApiException exception) {
        return ResponseEntity.status(exception.status()).body(error(
                exception.code(),
                exception.getMessage(),
                exception.details()
        ));
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            ConstraintViolationException.class,
            HttpMessageNotReadableException.class,
            ServletRequestBindingException.class,
            HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class
    })
    ResponseEntity<ApiErrorResponse> handleValidation(
            Exception exception,
            HttpServletRequest request
    ) {
        boolean authenticationRequest = request.getRequestURI().startsWith("/api/auth/");
        return ResponseEntity.badRequest().body(error(
                authenticationRequest ? "AUTH_REQUEST_INVALID" : "VALIDATION_FAILED",
                authenticationRequest
                        ? "Authentication request is invalid"
                        : "Request validation failed",
                Map.of()
        ));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiErrorResponse> handleFileTooLarge(
            MaxUploadSizeExceededException exception
    ) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(error(
                "FILE_TOO_LARGE",
                "Image size must not exceed 5 MB",
                Map.of()
        ));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiErrorResponse> handleNotFound(NoResourceFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error(
                "RESOURCE_NOT_FOUND",
                "The requested resource was not found",
                Map.of()
        ));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> handleUnexpected(
            Exception exception,
            HttpServletRequest request
    ) {
        String traceId = UUID.randomUUID().toString();
        LOGGER.log(
                System.Logger.Level.ERROR,
                "unexpectedRequestFailure traceId=" + traceId
                        + " method=" + request.getMethod()
                        + " uri=" + request.getRequestURI(),
                exception
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                new ApiErrorResponse(
                        "INTERNAL_ERROR",
                        "The request could not be completed",
                        traceId,
                        Map.of()
                ));
    }

    private ApiErrorResponse error(String code, String message, Map<String, Object> details) {
        return new ApiErrorResponse(code, message, UUID.randomUUID().toString(), details);
    }
}
