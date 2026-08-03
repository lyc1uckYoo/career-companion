package com.careercompanion.recruitment.application.enterprise.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.application.enterprise.application.EnterpriseApplicationQuery;
import com.careercompanion.recruitment.application.enterprise.application.EnterpriseApplicationService;
import com.careercompanion.recruitment.application.enterprise.application.EnterpriseApplicationViews;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@RestController
@Profile("identity")
@RequestMapping("/api/enterprise/applications")
@RequirePermission(Permission.ENTERPRISE_JOB_MANAGE)
public class EnterpriseApplicationController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(EnterpriseApplicationController.class);

    private final EnterpriseApplicationService service;

    public EnterpriseApplicationController(
            EnterpriseApplicationService service
    ) {
        this.service = service;
    }

    @GetMapping
    public ApplicationApiResponse<EnterpriseApplicationViews.Page> list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String jobId,
            @RequestParam(required = false) String keyword
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.list(
                        principal().principalId(),
                        EnterpriseApplicationQuery.parse(
                                page,
                                size,
                                status,
                                jobId,
                                keyword
                        )
                ),
                traceId
        );
    }

    @GetMapping("/stats")
    public ApplicationApiResponse<EnterpriseApplicationViews.Stats> stats() {
        return ApplicationApiResponse.success(
                service.stats(principal().principalId()),
                traceId()
        );
    }

    @GetMapping("/{applicationId}")
    public ApplicationApiResponse<EnterpriseApplicationViews.Detail> get(
            @PathVariable long applicationId
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.get(principal().principalId(), applicationId),
                traceId
        );
    }

    @PostMapping("/{applicationId}/transitions")
    public ApplicationApiResponse<EnterpriseApplicationViews.Detail>
            transition(
                    @PathVariable long applicationId,
                    @Valid @RequestBody
                    EnterpriseApplicationTransitionRequest request
            ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        EnterpriseApplicationViews.Detail result = loggedWrite(
                traceId,
                principal,
                applicationId,
                request.targetStatus().name(),
                request.version(),
                () -> service.transition(
                        principal.principalId(),
                        applicationId,
                        request.targetStatus(),
                        request.version(),
                        request.reason(),
                        traceId
                )
        );
        return ApplicationApiResponse.success(result, traceId);
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class,
            BindException.class
    })
    public ResponseEntity<ApiErrorResponse> handleMalformedRequest(
            Exception ignored
    ) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "APPLICATION_VALIDATION_FAILED",
                "Application request is invalid",
                traceId(),
                Map.of()
        ));
    }

    private <T> T loggedWrite(
            String traceId,
            AuthenticatedPrincipal principal,
            long applicationId,
            String targetStatus,
            long expectedVersion,
            Supplier<T> operation
    ) {
        long startedAt = System.nanoTime();
        try {
            T result = operation.get();
            LOGGER.info(
                    "enterpriseApplication traceId={} principalType={} "
                            + "principalId={} applicationId={} "
                            + "targetStatus={} expectedVersion={} "
                            + "result=SUCCESS durationMs={}",
                    traceId,
                    principal.principalType(),
                    principal.principalId(),
                    applicationId,
                    targetStatus,
                    expectedVersion,
                    TimeUnit.NANOSECONDS.toMillis(
                            System.nanoTime() - startedAt
                    )
            );
            return result;
        } catch (RuntimeException exception) {
            LOGGER.info(
                    "enterpriseApplication traceId={} principalType={} "
                            + "principalId={} applicationId={} "
                            + "targetStatus={} expectedVersion={} "
                            + "result=FAILED errorType={} durationMs={}",
                    traceId,
                    principal.principalType(),
                    principal.principalId(),
                    applicationId,
                    targetStatus,
                    expectedVersion,
                    errorType(exception),
                    TimeUnit.NANOSECONDS.toMillis(
                            System.nanoTime() - startedAt
                    )
            );
            throw exception;
        }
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
