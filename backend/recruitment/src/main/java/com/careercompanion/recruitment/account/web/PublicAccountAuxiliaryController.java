package com.careercompanion.recruitment.account.web;

import com.careercompanion.framework.auth.PublicEndpoint;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryService;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryViews;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.operations.log.OperationLogEntry;
import com.careercompanion.recruitment.operations.log.OperationLogRecorder;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequestMapping("/api/auth")
public class PublicAccountAuxiliaryController {

    private final AccountAuxiliaryService service;
    private final OperationLogRecorder logs;

    public PublicAccountAuxiliaryController(
            AccountAuxiliaryService service,
            OperationLogRecorder logs
    ) {
        this.service = service;
        this.logs = logs;
    }

    @PostMapping("/verification-codes")
    @PublicEndpoint
    public ApplicationApiResponse<AccountAuxiliaryViews.VerificationDelivery> sendCode(
            @RequestBody AccountRequests.VerificationCode request
    ) {
        return ok(service.sendPublicCode(request));
    }

    @PostMapping("/register/applicants")
    @PublicEndpoint
    public ResponseEntity<ApplicationApiResponse<AccountAuxiliaryViews.ApplicantPrincipal>>
    registerApplicant(@RequestBody AccountRequests.ApplicantRegistration request) {
        String traceId = UUID.randomUUID().toString();
        long started = System.nanoTime();
        try {
            AccountAuxiliaryViews.ApplicantPrincipal created =
                    service.registerApplicant(request);
            logs.record(OperationLogEntry.success(
                    "SYSTEM", null, "AUTH", "APPLICANT_REGISTER",
                    "APPLICANT_ACCOUNT", created.principalId(), started, traceId
            ));
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApplicationApiResponse.success(created, traceId));
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "SYSTEM", null, "AUTH", "APPLICANT_REGISTER",
                    null, null, exception.code(), started, traceId
            ));
            throw exception;
        }
    }

    @PostMapping("/register/enterprises")
    @PublicEndpoint
    public ResponseEntity<ApplicationApiResponse<AccountAuxiliaryViews.EnterprisePrincipal>>
    registerEnterprise(@RequestBody AccountRequests.EnterpriseRegistration request) {
        String traceId = UUID.randomUUID().toString();
        long started = System.nanoTime();
        try {
            AccountAuxiliaryViews.EnterprisePrincipal created =
                    service.registerEnterprise(request);
            logs.record(OperationLogEntry.success(
                    "SYSTEM", null, "AUTH", "ENTERPRISE_REGISTER",
                    "ENTERPRISE_ACCOUNT", created.principalId(), started, traceId
            ));
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApplicationApiResponse.success(created, traceId));
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "SYSTEM", null, "AUTH", "ENTERPRISE_REGISTER",
                    null, null, exception.code(), started, traceId
            ));
            throw exception;
        }
    }

    @PostMapping("/password-reset-verifications")
    @PublicEndpoint
    public ApplicationApiResponse<AccountAuxiliaryViews.ResetTicket> verifyReset(
            @RequestBody AccountRequests.PasswordResetVerification request
    ) {
        return ok(service.verifyPasswordReset(request));
    }

    @PostMapping("/password-resets")
    @PublicEndpoint
    public ApplicationApiResponse<Void> resetPassword(
            @RequestBody AccountRequests.PasswordReset request
    ) {
        String traceId = UUID.randomUUID().toString();
        long started = System.nanoTime();
        try {
            long applicantId = service.resetPassword(request);
            logs.record(OperationLogEntry.success(
                    "SYSTEM", null, "AUTH", "PASSWORD_RESET",
                    "APPLICANT_ACCOUNT", applicantId, started, traceId
            ));
            return ApplicationApiResponse.success(null, traceId);
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "SYSTEM", null, "AUTH", "PASSWORD_RESET",
                    null, null, exception.code(), started, traceId
            ));
            throw exception;
        }
    }

    private <T> ApplicationApiResponse<T> ok(T data) {
        return ApplicationApiResponse.success(data, UUID.randomUUID().toString());
    }
}
