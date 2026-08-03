package com.careercompanion.recruitment.profile.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.profile.application.ApplicantProfileService;
import com.careercompanion.recruitment.profile.application.ApplicantProfileView;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("identity")
@RequestMapping("/api/applicant/profile")
@RequirePermission(Permission.APPLICANT_SELF_MANAGE)
public class ApplicantProfileController {

    private final ApplicantProfileService service;

    public ApplicantProfileController(ApplicantProfileService service) {
        this.service = service;
    }

    @GetMapping
    public ApplicantProfileView get() {
        return service.get(PrincipalContext.require().principalId());
    }

    @PutMapping
    public ApplicantProfileView update(
            @Valid @RequestBody ApplicantProfileUpdateRequest request
    ) {
        return service.update(
                PrincipalContext.require().principalId(),
                request.toCommand()
        );
    }
}
