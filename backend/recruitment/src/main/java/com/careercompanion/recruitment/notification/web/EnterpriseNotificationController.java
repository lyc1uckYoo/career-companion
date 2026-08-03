package com.careercompanion.recruitment.notification.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.notification.application.NotificationQuery;
import com.careercompanion.recruitment.notification.application.NotificationService;
import com.careercompanion.recruitment.notification.application.NotificationViews;
import com.careercompanion.recruitment.notification.domain.NotificationRecipientType;
import com.careercompanion.recruitment.notification.domain.NotificationType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;
import java.util.UUID;

@RestController
@Profile("identity")
@RequestMapping("/api/enterprise/notifications")
@RequirePermission(Permission.ENTERPRISE_PROFILE_MANAGE)
public class EnterpriseNotificationController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(EnterpriseNotificationController.class);

    private final NotificationService service;

    public EnterpriseNotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public ApplicationApiResponse<NotificationViews.Page> list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String readStatus,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.list(
                        NotificationRecipientType.ENTERPRISE,
                        principal().principalId(),
                        NotificationQuery.parse(
                                page,
                                size,
                                readStatus,
                                category,
                                dateFrom,
                                dateTo
                        )
                ),
                traceId
        );
    }

    @GetMapping("/unread-count")
    public ApplicationApiResponse<NotificationViews.UnreadCount>
            unreadCount() {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.unreadCount(
                        NotificationRecipientType.ENTERPRISE,
                        principal().principalId()
                ),
                traceId
        );
    }

    @GetMapping("/{notificationId}")
    public ApplicationApiResponse<NotificationViews.Detail> get(
            @PathVariable long notificationId
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.get(
                        NotificationRecipientType.ENTERPRISE,
                        principal().principalId(),
                        notificationId
                ),
                traceId
        );
    }

    @PostMapping("/{notificationId}/read")
    public ApplicationApiResponse<NotificationViews.Detail> read(
            @PathVariable long notificationId
    ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        NotificationViews.Detail result = service.read(
                NotificationRecipientType.ENTERPRISE,
                principal.principalId(),
                notificationId
        );
        log(traceId, principal, notificationId, result.type(), "READ");
        return ApplicationApiResponse.success(result, traceId);
    }

    @PostMapping("/read-all")
    public ApplicationApiResponse<NotificationViews.ReadAllResult>
            readAll() {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        NotificationViews.ReadAllResult result = service.readAll(
                NotificationRecipientType.ENTERPRISE,
                principal.principalId()
        );
        log(traceId, principal, null, null, "READ_ALL");
        return ApplicationApiResponse.success(result, traceId);
    }

    @PostMapping("/{notificationId}/archive")
    public ApplicationApiResponse<NotificationViews.Detail> archive(
            @PathVariable long notificationId
    ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        NotificationViews.Detail result = service.archive(
                NotificationRecipientType.ENTERPRISE,
                principal.principalId(),
                notificationId
        );
        log(traceId, principal, notificationId, result.type(), "ARCHIVE");
        return ApplicationApiResponse.success(result, traceId);
    }

    @ExceptionHandler({
            MethodArgumentTypeMismatchException.class,
            BindException.class
    })
    public ResponseEntity<ApiErrorResponse> handleMalformedRequest(
            Exception ignored
    ) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "NOTIFICATION_VALIDATION_FAILED",
                "Notification request is invalid",
                traceId(),
                Map.of()
        ));
    }

    private void log(
            String traceId,
            AuthenticatedPrincipal principal,
            Long notificationId,
            NotificationType type,
            String action
    ) {
        LOGGER.info(
                "notification traceId={} recipientType={} notificationId={} "
                        + "type={} action={} result=SUCCESS",
                traceId,
                principal.principalType(),
                notificationId,
                type,
                action
        );
    }

    private AuthenticatedPrincipal principal() {
        return PrincipalContext.require();
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }
}
