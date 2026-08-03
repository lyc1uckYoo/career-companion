package com.careercompanion.recruitment.enterprise.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.recruitment.enterprise.application.EnterpriseProfileService;
import com.careercompanion.recruitment.enterprise.application.EnterpriseProfileView;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@Profile("identity")
@RequestMapping("/api/enterprise/profile")
@RequirePermission(Permission.ENTERPRISE_PROFILE_MANAGE)
public class EnterpriseProfileController {

    private final EnterpriseProfileService service;

    public EnterpriseProfileController(EnterpriseProfileService service) {
        this.service = service;
    }

    @GetMapping
    public EnterpriseProfileView get() {
        return service.get(principalId());
    }

    @PutMapping
    public EnterpriseProfileView update(
            @Valid @RequestBody EnterpriseProfileUpdateRequest request
    ) {
        return service.update(principalId(), request.toCommand());
    }

    @PostMapping("/review-submissions")
    public EnterpriseProfileView submit(
            @Valid @RequestBody EnterpriseReviewSubmissionRequest request
    ) {
        return service.submit(principalId(), request.version());
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<ApiErrorResponse> handleValidation(Exception ignored) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "ENTERPRISE_PROFILE_VALIDATION_FAILED",
                "Enterprise profile request is invalid",
                UUID.randomUUID().toString(),
                Map.of()
        ));
    }

    private long principalId() {
        return PrincipalContext.require().principalId();
    }
}
