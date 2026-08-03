package com.careercompanion.recruitment.account.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryService;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryViews;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.operations.log.OperationLogEntry;
import com.careercompanion.recruitment.operations.log.OperationLogRecorder;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequirePermission(Permission.APPLICANT_SELF_MANAGE)
@RequestMapping("/api/applicant/security")
public class ApplicantSecurityController {

    private final AccountAuxiliaryService service;
    private final OperationLogRecorder logs;

    public ApplicantSecurityController(
            AccountAuxiliaryService service,
            OperationLogRecorder logs
    ) {
        this.service = service;
        this.logs = logs;
    }

    @PostMapping("/password-code")
    public ApplicationApiResponse<AccountAuxiliaryViews.VerificationDelivery> sendCode() {
        return ApplicationApiResponse.success(
                service.sendPasswordChangeCode(principal().principalId()),
                UUID.randomUUID().toString()
        );
    }

    @PutMapping("/password")
    public ApplicationApiResponse<Void> changePassword(
            @RequestBody AccountRequests.PasswordChange request
    ) {
        AuthenticatedPrincipal actor = principal();
        String traceId = UUID.randomUUID().toString();
        long started = System.nanoTime();
        try {
            service.changePassword(actor.principalId(), request);
            logs.record(OperationLogEntry.success(
                    "USER", actor.principalId(), "AUTH", "PASSWORD_CHANGE",
                    "APPLICANT_ACCOUNT", actor.principalId(), started, traceId
            ));
            return ApplicationApiResponse.success(null, traceId);
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "USER", actor.principalId(), "AUTH", "PASSWORD_CHANGE",
                    "APPLICANT_ACCOUNT", actor.principalId(),
                    exception.code(), started, traceId
            ));
            throw exception;
        }
    }

    private AuthenticatedPrincipal principal() {
        return PrincipalContext.require();
    }
}
