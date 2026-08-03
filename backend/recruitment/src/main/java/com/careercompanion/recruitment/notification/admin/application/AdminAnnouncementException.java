package com.careercompanion.recruitment.notification.admin.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class AdminAnnouncementException extends ApiException {

    private AdminAnnouncementException(
            HttpStatus status,
            String code,
            String message
    ) {
        super(status, code, message);
    }

    public static AdminAnnouncementException validationFailed() {
        return new AdminAnnouncementException(
                HttpStatus.BAD_REQUEST,
                "ANNOUNCEMENT_VALIDATION_FAILED",
                "Announcement request is invalid"
        );
    }

    public static AdminAnnouncementException withdrawReasonRequired() {
        return new AdminAnnouncementException(
                HttpStatus.BAD_REQUEST,
                "ANNOUNCEMENT_WITHDRAW_REASON_REQUIRED",
                "Announcement withdrawal reason is required"
        );
    }

    public static AdminAnnouncementException notFound() {
        return new AdminAnnouncementException(
                HttpStatus.NOT_FOUND,
                "ANNOUNCEMENT_NOT_FOUND",
                "Announcement was not found"
        );
    }

    public static AdminAnnouncementException targetNotFound() {
        return new AdminAnnouncementException(
                HttpStatus.NOT_FOUND,
                "ANNOUNCEMENT_TARGET_NOT_FOUND",
                "Announcement target was not found"
        );
    }

    public static AdminAnnouncementException versionConflict() {
        return conflict(
                "ANNOUNCEMENT_VERSION_CONFLICT",
                "Announcement was changed by another request"
        );
    }

    public static AdminAnnouncementException stateConflict() {
        return conflict(
                "ANNOUNCEMENT_STATE_CONFLICT",
                "Announcement state does not allow this operation"
        );
    }

    private static AdminAnnouncementException conflict(
            String code,
            String message
    ) {
        return new AdminAnnouncementException(
                HttpStatus.CONFLICT,
                code,
                message
        );
    }
}
