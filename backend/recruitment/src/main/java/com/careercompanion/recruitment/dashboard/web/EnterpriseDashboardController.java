package com.careercompanion.recruitment.dashboard.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.dashboard.application.DashboardService;
import com.careercompanion.recruitment.dashboard.application.DashboardViews;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequirePermission(Permission.ENTERPRISE_PROFILE_MANAGE)
@RequestMapping("/api/enterprise/dashboard")
public class EnterpriseDashboardController {

    private final DashboardService service;

    public EnterpriseDashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping
    public ApplicationApiResponse<DashboardViews.Enterprise> get() {
        return ApplicationApiResponse.success(
                service.enterprise(PrincipalContext.require().principalId()),
                UUID.randomUUID().toString()
        );
    }
}
