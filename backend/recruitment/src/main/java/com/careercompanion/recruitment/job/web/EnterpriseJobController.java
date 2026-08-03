package com.careercompanion.recruitment.job.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.job.application.EnterpriseJobDetailView;
import com.careercompanion.recruitment.job.application.EnterpriseJobEventView;
import com.careercompanion.recruitment.job.application.EnterpriseJobException;
import com.careercompanion.recruitment.job.application.EnterpriseJobPageView;
import com.careercompanion.recruitment.job.application.EnterpriseJobQuery;
import com.careercompanion.recruitment.job.application.EnterpriseJobService;
import com.careercompanion.recruitment.job.application.EnterpriseJobStatsView;
import com.careercompanion.recruitment.job.domain.JobEventType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@RestController
@Profile("identity")
@RequestMapping("/api/enterprise/jobs")
@RequirePermission(Permission.ENTERPRISE_JOB_MANAGE)
public class EnterpriseJobController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(EnterpriseJobController.class);

    private final EnterpriseJobService service;

    public EnterpriseJobController(EnterpriseJobService service) {
        this.service = service;
    }

    @GetMapping
    public JobApiResponse<EnterpriseJobPageView> list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String city
    ) {
        String traceId = traceId();
        EnterpriseJobPageView result = service.list(
                principal().principalId(),
                EnterpriseJobQuery.parse(
                        page,
                        size,
                        keyword,
                        status,
                        employmentType,
                        city
                )
        );
        return JobApiResponse.success(result, traceId);
    }

    @GetMapping("/stats")
    public JobApiResponse<EnterpriseJobStatsView> stats() {
        return JobApiResponse.success(
                service.stats(principal().principalId()),
                traceId()
        );
    }

    @PostMapping
    public ResponseEntity<JobApiResponse<EnterpriseJobDetailView>> create(
            @RequestBody EnterpriseJobCreateRequest request
    ) {
        if (request == null) {
            throw EnterpriseJobException.validationFailed();
        }
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        EnterpriseJobDetailView result = loggedWrite(
                traceId,
                principal,
                null,
                "CREATE",
                null,
                () -> service.create(
                        principal.principalId(),
                        request.toCommand(),
                        traceId
                )
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(JobApiResponse.success(result, traceId));
    }

    @GetMapping("/{jobId}")
    public JobApiResponse<EnterpriseJobDetailView> get(
            @PathVariable long jobId
    ) {
        String traceId = traceId();
        return JobApiResponse.success(
                service.get(principal().principalId(), jobId),
                traceId
        );
    }

    @PutMapping("/{jobId}")
    public JobApiResponse<EnterpriseJobDetailView> update(
            @PathVariable long jobId,
            @RequestBody EnterpriseJobUpdateRequest request
    ) {
        if (request == null) {
            throw EnterpriseJobException.validationFailed();
        }
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        long version = request.requireVersion();
        EnterpriseJobDetailView result = loggedWrite(
                traceId,
                principal,
                jobId,
                "UPDATE_CONTENT",
                version,
                () -> service.update(
                        principal.principalId(),
                        jobId,
                        version,
                        request.toCommand(),
                        traceId
                )
        );
        return JobApiResponse.success(result, traceId);
    }

    @PostMapping("/{jobId}/review-submissions")
    public JobApiResponse<EnterpriseJobDetailView> submit(
            @PathVariable long jobId,
            @RequestBody EnterpriseJobVersionRequest request
    ) {
        if (request == null) {
            throw EnterpriseJobException.validationFailed();
        }
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        long version = request.requireVersion();
        EnterpriseJobDetailView result = loggedWrite(
                traceId,
                principal,
                jobId,
                "SUBMIT_REVIEW",
                version,
                () -> service.submit(
                        principal.principalId(),
                        jobId,
                        version,
                        traceId
                )
        );
        return JobApiResponse.success(result, traceId);
    }

    @PostMapping("/{jobId}/offline")
    public JobApiResponse<EnterpriseJobDetailView> offline(
            @PathVariable long jobId,
            @RequestBody EnterpriseJobOfflineRequest request
    ) {
        if (request == null) {
            throw EnterpriseJobException.validationFailed();
        }
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        long version = request.requireVersion();
        EnterpriseJobDetailView result = loggedWrite(
                traceId,
                principal,
                jobId,
                "OFFLINE",
                version,
                () -> service.offline(
                        principal.principalId(),
                        jobId,
                        version,
                        request.reason(),
                        traceId
                )
        );
        return JobApiResponse.success(result, traceId);
    }

    @PostMapping("/{jobId}/republish")
    public JobApiResponse<EnterpriseJobDetailView> republish(
            @PathVariable long jobId,
            @RequestBody EnterpriseJobRepublishRequest request
    ) {
        if (request == null) {
            throw EnterpriseJobException.validationFailed();
        }
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        long version = request.requireVersion();
        EnterpriseJobDetailView result = loggedWrite(
                traceId,
                principal,
                jobId,
                "REPUBLISH_OR_RENEW",
                version,
                () -> service.republish(
                        principal.principalId(),
                        jobId,
                        version,
                        request.requireExplicitExpiresAt(),
                        traceId
                )
        );
        return JobApiResponse.success(result, traceId);
    }

    @DeleteMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDraft(
            @PathVariable long jobId,
            @RequestParam long version
    ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        service.deleteDraft(
                principal.principalId(), jobId, version, traceId);
        LOGGER.info(
                "enterpriseJob traceId={} principalType={} principalId={} "
                        + "jobId={} action=DELETE_DRAFT version={} result=SUCCESS",
                traceId, principal.principalType(), principal.principalId(),
                jobId, version
        );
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
                "Job request is invalid",
                traceId(),
                Map.of()
        ));
    }

    private EnterpriseJobDetailView loggedWrite(
            String traceId,
            AuthenticatedPrincipal principal,
            Long jobId,
            String requestedAction,
            Long expectedVersion,
            Supplier<EnterpriseJobDetailView> operation
    ) {
        long startedAt = System.nanoTime();
        try {
            EnterpriseJobDetailView result = operation.get();
            logSuccessfulWrite(
                    traceId,
                    principal,
                    requestedAction,
                    expectedVersion,
                    result,
                    startedAt
            );
            return result;
        } catch (RuntimeException exception) {
            logWrite(
                    traceId,
                    principal,
                    jobId,
                    null,
                    requestedAction,
                    "UNKNOWN",
                    "UNKNOWN",
                    expectedVersion,
                    null,
                    "FAILED",
                    errorType(exception),
                    startedAt
            );
            throw exception;
        }
    }

    private void logSuccessfulWrite(
            String traceId,
            AuthenticatedPrincipal principal,
            String requestedAction,
            Long expectedVersion,
            EnterpriseJobDetailView result,
            long startedAt
    ) {
        try {
            EnterpriseJobEventView event = matchingEvent(
                    result,
                    requestedAction,
                    expectedVersion
            );
            Long beforeVersion = event == null
                    ? Long.valueOf(result.version())
                    : event.jobVersionBefore();
            logWrite(
                    traceId,
                    principal,
                    result.jobId(),
                    result.companyId(),
                    requestedAction,
                    event == null ? result.status().name()
                            : status(event.beforeStatus()),
                    result.status().name(),
                    beforeVersion,
                    result.version(),
                    "SUCCESS",
                    null,
                    startedAt
            );
        } catch (RuntimeException loggingFailure) {
            LOGGER.warn(
                    "enterpriseJob successLogFailure traceId={} jobId={} "
                            + "action={} errorType={}",
                    traceId,
                    result.jobId(),
                    requestedAction,
                    loggingFailure.getClass().getSimpleName()
            );
        }
    }

    private EnterpriseJobEventView matchingEvent(
            EnterpriseJobDetailView result,
            String requestedAction,
            Long expectedVersion
    ) {
        if (expectedVersion != null && result.version() == expectedVersion) {
            return null;
        }
        return result.events().stream()
                .filter(event -> event.jobVersionAfter() == result.version())
                .filter(event -> matches(requestedAction, event.eventType()))
                .findFirst()
                .orElse(null);
    }

    private boolean matches(String requestedAction, JobEventType eventType) {
        if (eventType == null) {
            return false;
        }
        return switch (requestedAction) {
            case "REPUBLISH_OR_RENEW" ->
                    eventType == JobEventType.REPUBLISH
                            || eventType == JobEventType.RENEW;
            default -> requestedAction.equals(eventType.name());
        };
    }

    private String status(Object status) {
        return status == null ? "NONE" : status.toString();
    }

    private void logWrite(
            String traceId,
            AuthenticatedPrincipal principal,
            Long jobId,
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
                "enterpriseJob traceId={} principalType={} principalId={} "
                        + "jobId={} companyId={} action={} beforeStatus={} afterStatus={} "
                        + "beforeVersion={} afterVersion={} result={} "
                        + "errorType={} durationMs={}",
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

    private AuthenticatedPrincipal principal() {
        return PrincipalContext.require();
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }
}
