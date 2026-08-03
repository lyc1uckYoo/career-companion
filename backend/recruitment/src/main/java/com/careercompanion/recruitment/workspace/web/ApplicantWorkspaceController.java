package com.careercompanion.recruitment.workspace.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.operations.log.OperationLogEntry;
import com.careercompanion.recruitment.operations.log.OperationLogRecorder;
import com.careercompanion.recruitment.workspace.application.WorkspaceService;
import com.careercompanion.recruitment.workspace.application.WorkspaceViews;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@Profile("identity")
@RequirePermission(Permission.APPLICANT_SELF_MANAGE)
@RequestMapping("/api/applicant")
public class ApplicantWorkspaceController {

    private final WorkspaceService service;
    private final OperationLogRecorder logs;

    public ApplicantWorkspaceController(
            WorkspaceService service,
            OperationLogRecorder logs
    ) {
        this.service = service;
        this.logs = logs;
    }

    @GetMapping("/application-workspace/dashboard")
    public ApplicationApiResponse<WorkspaceViews.Dashboard> dashboard() {
        return ok(service.dashboard(principal().principalId()));
    }

    @GetMapping("/application-workspace/trend")
    public ApplicationApiResponse<List<WorkspaceViews.TrendPoint>> trend(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate begin,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end
    ) {
        return ok(service.trend(principal().principalId(), begin, end));
    }

    @GetMapping("/application-workspace/recaps")
    public ApplicationApiResponse<WorkspaceViews.RecapPage> recaps(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String keyword
    ) {
        return ok(service.recaps(principal().principalId(), page, size, outcome, keyword));
    }

    @GetMapping("/application-workspace/recap-summary")
    public ApplicationApiResponse<WorkspaceViews.RecapSummary> recapSummary() {
        return ok(service.recapSummary(principal().principalId()));
    }

    @GetMapping("/applications/{applicationId}/workspace")
    public ApplicationApiResponse<WorkspaceViews.Workspace> get(
            @PathVariable long applicationId
    ) {
        return ok(service.get(principal().principalId(), applicationId));
    }

    @PutMapping("/applications/{applicationId}/workspace")
    public ApplicationApiResponse<WorkspaceViews.Workspace> update(
            @PathVariable long applicationId,
            @RequestBody WorkspaceUpdateRequest request
    ) {
        return logged(
                "WORKSPACE_UPDATE",
                "APPLICATION",
                applicationId,
                () -> service.update(principal().principalId(), applicationId, request)
        );
    }

    @PutMapping("/applications/{applicationId}/recap")
    public ApplicationApiResponse<WorkspaceViews.Workspace> recap(
            @PathVariable long applicationId,
            @RequestBody RecapRequest request
    ) {
        return logged(
                "RECAP_COMPLETE",
                "APPLICATION",
                applicationId,
                () -> service.completeRecap(principal().principalId(), applicationId, request)
        );
    }

    @PostMapping("/applications/{applicationId}/notes")
    public ResponseEntity<ApplicationApiResponse<WorkspaceViews.Note>> createNote(
            @PathVariable long applicationId,
            @RequestBody NoteRequest request
    ) {
        AuthenticatedPrincipal actor = principal();
        String traceId = UUID.randomUUID().toString();
        long started = System.nanoTime();
        try {
            WorkspaceViews.Note note =
                    service.createNote(actor.principalId(), applicationId, request);
            logs.record(OperationLogEntry.success(
                    "USER",
                    actor.principalId(),
                    "APPLICATION_WORKSPACE",
                    "NOTE_CREATE",
                    "APPLICATION_NOTE",
                    note.id(),
                    started,
                    traceId
            ));
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApplicationApiResponse.success(note, traceId));
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "USER",
                    actor.principalId(),
                    "APPLICATION_WORKSPACE",
                    "NOTE_CREATE",
                    "APPLICATION",
                    applicationId,
                    exception.code(),
                    started,
                    traceId
            ));
            throw exception;
        }
    }

    @PutMapping("/applications/{applicationId}/notes/{noteId}")
    public ApplicationApiResponse<WorkspaceViews.Note> updateNote(
            @PathVariable long applicationId,
            @PathVariable long noteId,
            @RequestBody NoteRequest request
    ) {
        return logged(
                "NOTE_UPDATE",
                "APPLICATION_NOTE",
                noteId,
                () -> service.updateNote(
                        principal().principalId(),
                        applicationId,
                        noteId,
                        request
                )
        );
    }

    @DeleteMapping("/applications/{applicationId}/notes/{noteId}")
    public ApplicationApiResponse<Void> deleteNote(
            @PathVariable long applicationId,
            @PathVariable long noteId,
            @RequestParam Integer version
    ) {
        return logged(
                "NOTE_DELETE",
                "APPLICATION_NOTE",
                noteId,
                () -> {
                    service.deleteNote(
                            principal().principalId(),
                            applicationId,
                            noteId,
                            version
                    );
                    return null;
                }
        );
    }

    private <T> ApplicationApiResponse<T> ok(T data) {
        return ApplicationApiResponse.success(data, UUID.randomUUID().toString());
    }

    private <T> ApplicationApiResponse<T> logged(
            String action,
            String targetType,
            long targetId,
            Operation<T> operation
    ) {
        AuthenticatedPrincipal actor = principal();
        String traceId = UUID.randomUUID().toString();
        long started = System.nanoTime();
        try {
            T result = operation.run();
            logs.record(OperationLogEntry.success(
                    "USER",
                    actor.principalId(),
                    "APPLICATION_WORKSPACE",
                    action,
                    targetType,
                    targetId,
                    started,
                    traceId
            ));
            return ApplicationApiResponse.success(result, traceId);
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "USER",
                    actor.principalId(),
                    "APPLICATION_WORKSPACE",
                    action,
                    targetType,
                    targetId,
                    exception.code(),
                    started,
                    traceId
            ));
            throw exception;
        }
    }

    private AuthenticatedPrincipal principal() {
        return PrincipalContext.require();
    }

    @FunctionalInterface
    private interface Operation<T> {
        T run();
    }
}
