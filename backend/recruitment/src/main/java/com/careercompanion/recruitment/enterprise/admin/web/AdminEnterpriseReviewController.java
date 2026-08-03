package com.careercompanion.recruitment.enterprise.admin.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewDecisionCommand;
import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewDetailView;
import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewException;
import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewPageView;
import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewQuery;
import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@Profile("identity")
@RequestMapping("/api/admin/enterprise-reviews")
@RequirePermission(Permission.ADMIN_ENTERPRISE_REVIEW)
public class AdminEnterpriseReviewController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AdminEnterpriseReviewController.class);

    private final AdminEnterpriseReviewService service;

    public AdminEnterpriseReviewController(AdminEnterpriseReviewService service) {
        this.service = service;
    }

    @GetMapping
    public AdminEnterpriseReviewPageView list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(required = false) String accountStatus
    ) {
        return service.list(AdminEnterpriseReviewQuery.parse(
                page,
                size,
                keyword,
                reviewStatus,
                accountStatus
        ));
    }

    @GetMapping("/{companyId}")
    public AdminEnterpriseReviewDetailView get(
            @PathVariable long companyId
    ) {
        return service.get(companyId);
    }

    @PostMapping("/{companyId}/decisions")
    public AdminEnterpriseReviewDetailView decide(
            @PathVariable long companyId,
            @RequestBody AdminEnterpriseReviewDecisionRequest request
    ) {
        AuthenticatedPrincipal principal = PrincipalContext.require();
        String traceId = UUID.randomUUID().toString();
        long startedAt = System.nanoTime();
        AdminEnterpriseReviewDecisionCommand command = null;
        try {
            if (request == null) {
                throw AdminEnterpriseReviewException.validationFailed();
            }
            command = request.toCommand();
            AdminEnterpriseReviewDetailView result = service.decide(
                    principal.principalId(),
                    companyId,
                    command,
                    traceId
            );
            logDecision(
                    traceId,
                    principal,
                    companyId,
                    command.decision().name(),
                    "PENDING_REVIEW",
                    result.reviewStatus().name(),
                    "SUCCESS",
                    startedAt,
                    null
            );
            return result;
        } catch (RuntimeException exception) {
            logDecision(
                    traceId,
                    principal,
                    companyId,
                    command == null ? "UNKNOWN" : command.decision().name(),
                    "UNKNOWN",
                    "UNKNOWN",
                    "FAILED",
                    startedAt,
                    errorType(exception)
            );
            throw exception;
        }
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleMalformedRequest(
            HttpMessageNotReadableException ignored
    ) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "ENTERPRISE_PROFILE_VALIDATION_FAILED",
                "Enterprise review request is invalid",
                UUID.randomUUID().toString(),
                Map.of()
        ));
    }

    private String errorType(RuntimeException exception) {
        return exception instanceof ApiException apiException
                ? apiException.code()
                : exception.getClass().getSimpleName();
    }

    private void logDecision(
            String traceId,
            AuthenticatedPrincipal principal,
            long companyId,
            String action,
            String beforeStatus,
            String afterStatus,
            String result,
            long startedAt,
            String errorType
    ) {
        long durationMs = TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startedAt
        );
        LOGGER.info(
                "enterpriseReview traceId={} principalType={} principalId={} "
                        + "companyId={} action={} beforeStatus={} afterStatus={} "
                        + "result={} errorType={} durationMs={}",
                traceId,
                principal.principalType(),
                principal.principalId(),
                companyId,
                action,
                beforeStatus,
                afterStatus,
                result,
                errorType,
                durationMs
        );
    }
}
