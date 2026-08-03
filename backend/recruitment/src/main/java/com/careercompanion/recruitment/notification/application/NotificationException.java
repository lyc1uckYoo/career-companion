package com.careercompanion.recruitment.notification.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class NotificationException extends ApiException {

    private NotificationException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static NotificationException validationFailed() {
        return new NotificationException(
                HttpStatus.BAD_REQUEST,
                "NOTIFICATION_VALIDATION_FAILED",
                "Notification request is invalid"
        );
    }

    public static NotificationException notFound() {
        return new NotificationException(
                HttpStatus.NOT_FOUND,
                "NOTIFICATION_NOT_FOUND",
                "Notification was not found"
        );
    }
}
