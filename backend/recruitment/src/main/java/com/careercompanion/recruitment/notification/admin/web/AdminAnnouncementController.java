package com.careercompanion.recruitment.notification.admin.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementException;
import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementQuery;
import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementService;
import com.careercompanion.recruitment.notification.admin.application.AdminAnnouncementViews;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;
import java.util.UUID;

@RestController
@Profile("identity")
@RequestMapping("/api/admin/system-announcements")
@RequirePermission(Permission.ADMIN_NOTIFICATION_MANAGE)
public class AdminAnnouncementController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AdminAnnouncementController.class);

    private final AdminAnnouncementService service;

    public AdminAnnouncementController(AdminAnnouncementService service) {
        this.service = service;
    }

    @GetMapping
    public ApplicationApiResponse<AdminAnnouncementViews.Page> list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String audienceType,
            @RequestParam(required = false) String keyword
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.list(AdminAnnouncementQuery.parse(
                        page,
                        size,
                        status,
                        audienceType,
                        keyword
                )),
                traceId
        );
    }

    @GetMapping("/{announcementId}")
    public ApplicationApiResponse<AdminAnnouncementViews.Detail> get(
            @PathVariable long announcementId
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.get(announcementId),
                traceId
        );
    }

    @PostMapping
    public ResponseEntity<
            ApplicationApiResponse<AdminAnnouncementViews.Detail>
            > create(
                    @RequestBody(required = false)
                    AdminAnnouncementCreateRequest request
            ) {
        if (request == null) {
            throw AdminAnnouncementException.validationFailed();
        }
        AuthenticatedPrincipal principal = PrincipalContext.require();
        String traceId = traceId();
        AdminAnnouncementViews.Detail detail = service.create(
                principal.principalId(),
                request.toCommand(),
                traceId
        );
        log(principal, detail, "CREATE", traceId);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApplicationApiResponse.success(detail, traceId)
        );
    }

    @PutMapping("/{announcementId}")
    public ApplicationApiResponse<AdminAnnouncementViews.Detail> update(
            @PathVariable long announcementId,
            @RequestBody(required = false)
            AdminAnnouncementUpdateRequest request
    ) {
        if (request == null) {
            throw AdminAnnouncementException.validationFailed();
        }
        AuthenticatedPrincipal principal = PrincipalContext.require();
        String traceId = traceId();
        AdminAnnouncementViews.Detail detail = service.update(
                principal.principalId(),
                announcementId,
                request.toCommand(),
                traceId
        );
        log(principal, detail, "UPDATE", traceId);
        return ApplicationApiResponse.success(detail, traceId);
    }

    @PostMapping("/{announcementId}/publish")
    public ApplicationApiResponse<AdminAnnouncementViews.Detail> publish(
            @PathVariable long announcementId,
            @RequestBody(required = false)
            AdminAnnouncementPublishRequest request
    ) {
        if (request == null) {
            throw AdminAnnouncementException.validationFailed();
        }
        AuthenticatedPrincipal principal = PrincipalContext.require();
        String traceId = traceId();
        AdminAnnouncementViews.Detail detail = service.publish(
                principal.principalId(),
                announcementId,
                request.toCommand(),
                traceId
        );
        log(principal, detail, "PUBLISH", traceId);
        return ApplicationApiResponse.success(detail, traceId);
    }

    @PostMapping("/{announcementId}/withdraw")
    public ApplicationApiResponse<AdminAnnouncementViews.Detail> withdraw(
            @PathVariable long announcementId,
            @RequestBody(required = false)
            AdminAnnouncementWithdrawRequest request
    ) {
        if (request == null) {
            throw AdminAnnouncementException.withdrawReasonRequired();
        }
        AuthenticatedPrincipal principal = PrincipalContext.require();
        String traceId = traceId();
        AdminAnnouncementViews.Detail detail = service.withdraw(
                principal.principalId(),
                announcementId,
                request.toCommand(),
                traceId
        );
        log(principal, detail, "WITHDRAW", traceId);
        return ApplicationApiResponse.success(detail, traceId);
    }

    @DeleteMapping("/{announcementId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDraft(
            @PathVariable long announcementId,
            @RequestBody(required = false)
            AdminAnnouncementDeleteRequest request
    ) {
        if (request == null) {
            throw AdminAnnouncementException.validationFailed();
        }
        AuthenticatedPrincipal principal = PrincipalContext.require();
        String traceId = traceId();
        long version = request.requireVersion();
        service.deleteDraft(
                principal.principalId(), announcementId, version, traceId);
        LOGGER.info(
                "adminAnnouncement traceId={} principalType={} principalId={} "
                        + "announcementId={} action=DELETE_DRAFT version={} "
                        + "result=SUCCESS",
                traceId, principal.principalType(), principal.principalId(),
                announcementId, version
        );
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            BindException.class
    })
    public ResponseEntity<ApiErrorResponse> handleMalformedRequest(
            Exception ignored
    ) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "ANNOUNCEMENT_VALIDATION_FAILED",
                "Announcement request is invalid",
                traceId(),
                Map.of()
        ));
    }

    private void log(
            AuthenticatedPrincipal principal,
            AdminAnnouncementViews.Detail detail,
            String action,
            String traceId
    ) {
        LOGGER.info(
                "adminAnnouncement traceId={} principalType={} principalId={} "
                        + "announcementId={} action={} status={} version={} "
                        + "result=SUCCESS",
                traceId,
                principal.principalType(),
                principal.principalId(),
                detail.id(),
                action,
                detail.status(),
                detail.version()
        );
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }
}
