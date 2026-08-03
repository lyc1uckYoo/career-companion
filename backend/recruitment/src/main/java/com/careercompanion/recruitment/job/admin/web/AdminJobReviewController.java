package com.careercompanion.recruitment.job.admin.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.job.admin.application.AdminJobReviewDecisionCommand;
import com.careercompanion.recruitment.job.admin.application.AdminJobReviewDetailView;
import com.careercompanion.recruitment.job.admin.application.AdminJobReviewException;
import com.careercompanion.recruitment.job.admin.application.AdminJobReviewPageView;
import com.careercompanion.recruitment.job.admin.application.AdminJobReviewQuery;
import com.careercompanion.recruitment.job.admin.application.AdminJobReviewService;
import com.careercompanion.recruitment.job.web.JobApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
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
@RequestMapping("/api/admin/job-reviews")
@RequirePermission(Permission.ADMIN_JOB_REVIEW)
public class AdminJobReviewController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AdminJobReviewController.class);

    private final AdminJobReviewService service;

    public AdminJobReviewController(AdminJobReviewService service) {
        this.service = service;
    }

    @GetMapping
    public JobApiResponse<AdminJobReviewPageView> list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String city
    ) {
        String traceId = traceId();
        return JobApiResponse.success(
                service.list(AdminJobReviewQuery.parse(
                        page,
                        size,
                        keyword,
                        status,
                        employmentType,
                        city
                )),
                traceId
        );
    }

    @GetMapping("/{jobId}")
    public JobApiResponse<AdminJobReviewDetailView> get(
            @PathVariable long jobId
    ) {
        String traceId = traceId();
        return JobApiResponse.success(service.get(jobId), traceId);
    }

    @PostMapping("/{jobId}/decisions")
    public JobApiResponse<AdminJobReviewDetailView> decide(
            @PathVariable long jobId,
            @RequestBody AdminJobReviewDecisionRequest request
    ) {
        if (request == null) {
            throw AdminJobReviewException.validationFailed();
        }
        AuthenticatedPrincipal principal = PrincipalContext.require();
        String traceId = traceId();
        long startedAt = System.nanoTime();
        AdminJobReviewDecisionCommand command = null;
        try {
            command = request.toCommand();
            AdminJobReviewDetailView result = service.decide(
                    principal.principalId(),
                    jobId,
                    command,
                    traceId
            );
            logDecision(
                    traceId,
                    principal,
                    result.jobId(),
                    result.companyId(),
                    command.decision().name(),
                    "PENDING_REVIEW",
                    result.status().name(),
                    command.version(),
                    result.version(),
                    "SUCCESS",
                    null,
                    startedAt
            );
            return JobApiResponse.success(result, traceId);
        } catch (RuntimeException exception) {
            logDecision(
                    traceId,
                    principal,
                    jobId,
                    null,
                    command == null ? "UNKNOWN" : command.decision().name(),
                    "UNKNOWN",
                    "UNKNOWN",
                    command == null ? null : command.version(),
                    null,
                    "FAILED",
                    errorType(exception),
                    startedAt
            );
            throw exception;
        }
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiErrorResponse> handleMalformedRequest(
            Exception ignored
    ) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "JOB_VALIDATION_FAILED",
                "Job review request is invalid",
                traceId(),
                Map.of()
        ));
    }

    private void logDecision(
            String traceId,
            AuthenticatedPrincipal principal,
            long jobId,
            Long companyId,
            String action,
            String beforeStatus,
            String afterStatus,
            Long beforeVersion,
            Long afterVersion,
            String result,
            String errorType,
            long startedAt
    ) {
        LOGGER.info(
                "adminJobReview traceId={} principalType={} principalId={} "
                        + "jobId={} companyId={} action={} beforeStatus={} "
                        + "afterStatus={} beforeVersion={} afterVersion={} "
                        + "result={} errorType={} durationMs={}",
                traceId,
                principal.principalType(),
                principal.principalId(),
                jobId,
                companyId,
                action,
                beforeStatus,
                afterStatus,
                beforeVersion,
                afterVersion,
                result,
                errorType,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
        );
    }

    private String errorType(RuntimeException exception) {
        return exception instanceof ApiException apiException
                ? apiException.code()
                : exception.getClass().getSimpleName();
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }
}
