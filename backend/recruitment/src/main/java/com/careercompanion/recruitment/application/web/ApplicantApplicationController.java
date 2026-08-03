package com.careercompanion.recruitment.application.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.application.application.ApplicantApplicationQuery;
import com.careercompanion.recruitment.application.application.ApplicantApplicationService;
import com.careercompanion.recruitment.application.application.ApplicantApplicationViews;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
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
@RequestMapping("/api/applicant/applications")
@RequirePermission(Permission.APPLICANT_SELF_MANAGE)
public class ApplicantApplicationController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ApplicantApplicationController.class);

    private final ApplicantApplicationService service;

    public ApplicantApplicationController(
            ApplicantApplicationService service
    ) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApplicationApiResponse<
            ApplicantApplicationViews.Detail>> submit(
            @RequestHeader(
                    name = "Idempotency-Key",
                    required = false
            ) String idempotencyKey,
            @Valid @RequestBody ApplicationSubmitRequest request
    ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        ApplicantApplicationViews.Submission result = loggedWrite(
                traceId,
                principal,
                null,
                "SUBMIT",
                () -> service.submit(
                        principal.principalId(),
                        request.jobId(),
                        request.resumeId(),
                        idempotencyKey,
                        traceId
                )
        );
        HttpStatus status = result.created()
                ? HttpStatus.CREATED
                : HttpStatus.OK;
        return ResponseEntity.status(status).body(
                ApplicationApiResponse.success(
                        result.application(),
                        traceId
                )
        );
    }

    @GetMapping
    public ApplicationApiResponse<ApplicantApplicationViews.Page> list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.list(
                        principal().principalId(),
                        ApplicantApplicationQuery.parse(
                                page,
                                size,
                                status,
                                keyword
                        )
                ),
                traceId
        );
    }

    @GetMapping("/{applicationId}")
    public ApplicationApiResponse<ApplicantApplicationViews.Detail> get(
            @PathVariable long applicationId
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.get(principal().principalId(), applicationId),
                traceId
        );
    }

    @PostMapping("/{applicationId}/withdraw")
    public ApplicationApiResponse<ApplicantApplicationViews.Detail> withdraw(
            @PathVariable long applicationId,
            @Valid @RequestBody ApplicationWithdrawRequest request
    ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        ApplicantApplicationViews.Detail result = loggedWrite(
                traceId,
                principal,
                applicationId,
                "WITHDRAW",
                () -> service.withdraw(
                        principal.principalId(),
                        applicationId,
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
            Long applicationId,
            String action,
            Supplier<T> operation
    ) {
        long startedAt = System.nanoTime();
        try {
            T result = operation.get();
            LOGGER.info(
                    "applicantApplication traceId={} principalType={} "
                            + "principalId={} applicationId={} action={} "
                            + "result=SUCCESS durationMs={}",
                    traceId,
                    principal.principalType(),
                    principal.principalId(),
                    applicationId,
                    action,
                    TimeUnit.NANOSECONDS.toMillis(
                            System.nanoTime() - startedAt
                    )
            );
            return result;
        } catch (RuntimeException exception) {
            LOGGER.info(
                    "applicantApplication traceId={} principalType={} "
                            + "principalId={} applicationId={} action={} "
                            + "result=FAILED errorType={} durationMs={}",
                    traceId,
                    principal.principalType(),
                    principal.principalId(),
                    applicationId,
                    action,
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
