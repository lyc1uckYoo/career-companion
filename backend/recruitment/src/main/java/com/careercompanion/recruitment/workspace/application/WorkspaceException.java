package com.careercompanion.recruitment.workspace.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class WorkspaceException extends ApiException {

    private WorkspaceException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static WorkspaceException validation() {
        return new WorkspaceException(
                HttpStatus.BAD_REQUEST,
                "ACCOUNT_VALIDATION_FAILED",
                "Application workspace request is invalid"
        );
    }

    public static WorkspaceException applicationNotFound() {
        return new WorkspaceException(
                HttpStatus.NOT_FOUND,
                "APPLICATION_NOT_FOUND",
                "Application was not found"
        );
    }

    public static WorkspaceException workspaceConflict() {
        return new WorkspaceException(
                HttpStatus.CONFLICT,
                "APPLICATION_WORKSPACE_VERSION_CONFLICT",
                "Application workspace version is stale"
        );
    }

    public static WorkspaceException recapCompleted() {
        return new WorkspaceException(
                HttpStatus.CONFLICT,
                "APPLICATION_RECAP_ALREADY_COMPLETED",
                "Application recap is already completed"
        );
    }

    public static WorkspaceException recapStatusConflict() {
        return new WorkspaceException(
                HttpStatus.CONFLICT,
                "APPLICATION_RECAP_STATUS_CONFLICT",
                "Application status does not allow this recap outcome"
        );
    }

    public static WorkspaceException noteNotFound() {
        return new WorkspaceException(
                HttpStatus.NOT_FOUND,
                "APPLICATION_NOTE_NOT_FOUND",
                "Application note was not found"
        );
    }

    public static WorkspaceException noteConflict() {
        return new WorkspaceException(
                HttpStatus.CONFLICT,
                "APPLICATION_NOTE_VERSION_CONFLICT",
                "Application note version is stale"
        );
    }
}
