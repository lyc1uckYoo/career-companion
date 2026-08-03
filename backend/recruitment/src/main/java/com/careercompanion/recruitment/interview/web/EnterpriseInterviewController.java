package com.careercompanion.recruitment.interview.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.interview.application.EnterpriseInterviewQuery;
import com.careercompanion.recruitment.interview.application.EnterpriseInterviewService;
import com.careercompanion.recruitment.interview.application.InterviewViews;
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
@RequestMapping("/api/enterprise")
public class EnterpriseInterviewController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(EnterpriseInterviewController.class);

    private final EnterpriseInterviewService service;

    public EnterpriseInterviewController(EnterpriseInterviewService service) {
        this.service = service;
    }

    @PostMapping("/applications/{applicationId}/interviews")
    @RequirePermission(Permission.ENTERPRISE_JOB_MANAGE)
    public ResponseEntity<ApplicationApiResponse<InterviewViews.Detail>>
            schedule(
                    @PathVariable long applicationId,
                    @RequestBody InterviewScheduleRequest request
            ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        InterviewViews.Detail result = logged(
                traceId,
                principal,
                null,
                "SCHEDULE",
                () -> service.schedule(
                        principal.principalId(),
                        applicationId,
                        request.scheduledStartAt(),
                        request.durationMinutes(),
                        request.method(),
                        request.locationDetails(),
                        request.enterpriseNote(),
                        traceId
                )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApplicationApiResponse.success(result, traceId)
        );
    }

    @GetMapping("/interviews")
    @RequirePermission(Permission.ENTERPRISE_PROFILE_MANAGE)
    public ApplicationApiResponse<InterviewViews.Page> list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) String jobId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(required = false) String sort
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.list(
                        principal().principalId(),
                        EnterpriseInterviewQuery.parse(
                                page,
                                size,
                                status,
                                method,
                                jobId,
                                keyword,
                                dateFrom,
                                dateTo,
                                sort
                        )
                ),
                traceId
        );
    }

    @GetMapping("/interviews/stats")
    @RequirePermission(Permission.ENTERPRISE_PROFILE_MANAGE)
    public ApplicationApiResponse<InterviewViews.EnterpriseStats> stats() {
        return ApplicationApiResponse.success(
                service.stats(principal().principalId()),
                traceId()
        );
    }

    @GetMapping("/interviews/{interviewId}")
    @RequirePermission(Permission.ENTERPRISE_PROFILE_MANAGE)
    public ApplicationApiResponse<InterviewViews.Detail> get(
            @PathVariable long interviewId
    ) {
        String traceId = traceId();
        return ApplicationApiResponse.success(
                service.get(principal().principalId(), interviewId),
                traceId
        );
    }

    @PostMapping("/interviews/{interviewId}/reschedules")
    @RequirePermission(Permission.ENTERPRISE_JOB_MANAGE)
    public ApplicationApiResponse<InterviewViews.Detail> reschedule(
            @PathVariable long interviewId,
            @RequestBody InterviewRescheduleRequest request
    ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        InterviewViews.Detail result = logged(
                traceId,
                principal,
                interviewId,
                "RESCHEDULE",
                () -> service.reschedule(
                        principal.principalId(),
                        interviewId,
                        request.requiredVersion(),
                        request.scheduledStartAt(),
                        request.requiredDurationMinutes(),
                        request.method(),
                        request.locationDetails(),
                        request.enterpriseNote(),
                        traceId
                )
        );
        return ApplicationApiResponse.success(result, traceId);
    }

    @PostMapping("/interviews/{interviewId}/transitions")
    @RequirePermission(Permission.ENTERPRISE_JOB_MANAGE)
    public ApplicationApiResponse<InterviewViews.Detail> transition(
            @PathVariable long interviewId,
            @RequestBody InterviewTransitionRequest request
    ) {
        AuthenticatedPrincipal principal = principal();
        String traceId = traceId();
        InterviewViews.Detail result = logged(
                traceId,
                principal,
                interviewId,
                request.targetStatus() == null
                        ? "UNKNOWN"
                        : request.targetStatus().name(),
                () -> service.transition(
                        principal.principalId(),
                        interviewId,
                        request.targetStatus(),
                        request.requiredVersion(),
                        request.reason(),
                        request.reasonPresent(),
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
                "INTERVIEW_VALIDATION_FAILED",
                "Interview request is invalid",
                traceId(),
                Map.of()
        ));
    }

    private <T> T logged(
            String traceId,
            AuthenticatedPrincipal principal,
            Long interviewId,
            String action,
            Supplier<T> operation
    ) {
        long startedAt = System.nanoTime();
        try {
            T result = operation.get();
            LOGGER.info(
                    "interview traceId={} principalType={} principalId={} "
                            + "interviewId={} action={} result=SUCCESS "
                            + "durationMs={}",
                    traceId,
                    principal.principalType(),
                    principal.principalId(),
                    interviewId,
                    action,
                    TimeUnit.NANOSECONDS.toMillis(
                            System.nanoTime() - startedAt
                    )
            );
            return result;
        } catch (RuntimeException exception) {
            LOGGER.info(
                    "interview traceId={} principalType={} principalId={} "
                            + "interviewId={} action={} result=FAILED "
                            + "errorType={} durationMs={}",
                    traceId,
                    principal.principalType(),
                    principal.principalId(),
                    interviewId,
                    action,
                    exception instanceof ApiException apiException
                            ? apiException.code()
                            : exception.getClass().getSimpleName(),
                    TimeUnit.NANOSECONDS.toMillis(
                            System.nanoTime() - startedAt
                    )
            );
            throw exception;
        }
    }

    private AuthenticatedPrincipal principal() {
        return PrincipalContext.require();
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }
}
