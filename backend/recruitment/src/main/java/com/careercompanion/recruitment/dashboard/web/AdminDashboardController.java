package com.careercompanion.recruitment.dashboard.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.dashboard.application.DashboardService;
import com.careercompanion.recruitment.dashboard.application.DashboardViews;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequirePermission(Permission.ADMIN_OPERATIONS_READ)
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {

    private final DashboardService service;

    public AdminDashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping
    public ApplicationApiResponse<DashboardViews.Admin> get(
            @RequestParam(defaultValue = "7_DAYS") String range
    ) {
        return ApplicationApiResponse.success(
                service.admin(range),
                UUID.randomUUID().toString()
        );
    }
}
