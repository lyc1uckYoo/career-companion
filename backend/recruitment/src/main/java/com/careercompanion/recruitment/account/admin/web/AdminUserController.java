package com.careercompanion.recruitment.account.admin.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.account.admin.application.AdminAccountOperationsService;
import com.careercompanion.recruitment.account.admin.application.AdminAccountQueries;
import com.careercompanion.recruitment.account.admin.application.AdminAccountViews;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequirePermission(Permission.ADMIN_ACCOUNT_MANAGE)
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AdminAccountOperationsService service;

    public AdminUserController(AdminAccountOperationsService service) {
        this.service = service;
    }

    @GetMapping
    public ApplicationApiResponse<AdminAccountViews.Page<AdminAccountViews.UserItem>>
    list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword
    ) {
        return ok(service.users(
                AdminAccountQueries.User.parse(page, size, status, keyword)
        ));
    }

    @GetMapping("/statistics")
    public ApplicationApiResponse<AdminAccountViews.UserStatistics> statistics() {
        return ok(service.userStatistics());
    }

    @GetMapping("/{id}")
    public ApplicationApiResponse<AdminAccountViews.UserItem> get(
            @PathVariable long id
    ) {
        return ok(service.user(id));
    }

    @PutMapping("/{id}/status")
    public ApplicationApiResponse<AdminAccountViews.UserItem> updateStatus(
            @PathVariable long id,
            @RequestBody AdminAccountRequests.StatusUpdate request
    ) {
        String traceId = UUID.randomUUID().toString();
        AdminAccountViews.UserItem updated =
                service.updateUserStatus(id, request);
        return ApplicationApiResponse.success(updated, traceId);
    }

    private <T> ApplicationApiResponse<T> ok(T data) {
        return ApplicationApiResponse.success(
                data, UUID.randomUUID().toString()
        );
    }
}
