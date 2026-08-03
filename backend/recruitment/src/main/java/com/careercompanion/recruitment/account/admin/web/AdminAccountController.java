package com.careercompanion.recruitment.account.admin.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.account.admin.application.AdminAccountOperationsService;
import com.careercompanion.recruitment.account.admin.application.AdminAccountQueries;
import com.careercompanion.recruitment.account.admin.application.AdminAccountViews;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.operations.log.OperationLogEntry;
import com.careercompanion.recruitment.operations.log.OperationLogRecorder;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequirePermission(Permission.ADMIN_ACCOUNT_MANAGE)
@RequestMapping("/api/admin/accounts")
public class AdminAccountController {

    private final AdminAccountOperationsService service;
    private final OperationLogRecorder logs;

    public AdminAccountController(
            AdminAccountOperationsService service,
            OperationLogRecorder logs
    ) {
        this.service = service;
        this.logs = logs;
    }

    @GetMapping
    public ApplicationApiResponse<AdminAccountViews.Page<AdminAccountViews.AdminItem>>
    list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String roleCode,
            @RequestParam(required = false) String keyword
    ) {
        return ok(service.admins(AdminAccountQueries.Admin.parse(
                page, size, status, roleCode, keyword
        )));
    }

    @PostMapping
    public ResponseEntity<ApplicationApiResponse<AdminAccountViews.AdminItem>> create(
            @RequestBody AdminAccountRequests.Create request
    ) {
        long actorId = PrincipalContext.require().principalId();
        String traceId = UUID.randomUUID().toString();
        long started = System.nanoTime();
        try {
            AdminAccountViews.AdminItem created = service.create(request);
            logs.record(OperationLogEntry.success(
                    "ADMIN", actorId, "ADMIN_ACCOUNT",
                    "ADMIN_ACCOUNT_CREATE", "ADMIN_ACCOUNT",
                    created.id(), started, traceId
            ));
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApplicationApiResponse.success(created, traceId));
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "ADMIN", actorId, "ADMIN_ACCOUNT",
                    "ADMIN_ACCOUNT_CREATE", "ADMIN_ACCOUNT",
                    null, exception.code(), started, traceId
            ));
            throw exception;
        }
    }

    @PutMapping("/{id}")
    public ApplicationApiResponse<AdminAccountViews.AdminItem> update(
            @PathVariable long id,
            @RequestBody AdminAccountRequests.Update request
    ) {
        return write(id, "ADMIN_ACCOUNT_UPDATE", () ->
                service.update(
                        PrincipalContext.require().principalId(), id, request
                )
        );
    }

    @PutMapping("/{id}/status")
    public ApplicationApiResponse<AdminAccountViews.AdminItem> updateStatus(
            @PathVariable long id,
            @RequestBody AdminAccountRequests.StatusUpdate request
    ) {
        return write(id, "ADMIN_ACCOUNT_STATUS_UPDATE", () ->
                service.updateStatus(
                        PrincipalContext.require().principalId(), id, request
                )
        );
    }

    private ApplicationApiResponse<AdminAccountViews.AdminItem> write(
            long targetId,
            String action,
            WriteAction operation
    ) {
        long actorId = PrincipalContext.require().principalId();
        String traceId = UUID.randomUUID().toString();
        long started = System.nanoTime();
        try {
            AdminAccountViews.AdminItem result = operation.run();
            logs.record(OperationLogEntry.success(
                    "ADMIN", actorId, "ADMIN_ACCOUNT", action,
                    "ADMIN_ACCOUNT", targetId, started, traceId
            ));
            return ApplicationApiResponse.success(result, traceId);
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "ADMIN", actorId, "ADMIN_ACCOUNT", action,
                    "ADMIN_ACCOUNT", targetId, exception.code(), started, traceId
            ));
            throw exception;
        }
    }

    private <T> ApplicationApiResponse<T> ok(T data) {
        return ApplicationApiResponse.success(
                data, UUID.randomUUID().toString()
        );
    }

    @FunctionalInterface
    private interface WriteAction {
        AdminAccountViews.AdminItem run();
    }
}
