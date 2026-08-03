package com.careercompanion.recruitment.account.admin.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.account.admin.application.AdminAccountOperationsService;
import com.careercompanion.recruitment.account.admin.application.AdminAccountQueries;
import com.careercompanion.recruitment.account.admin.application.AdminAccountViews;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@Profile("identity")
@RequirePermission(Permission.ADMIN_OPERATIONS_READ)
@RequestMapping("/api/admin/operation-logs")
public class AdminOperationLogController {

    private final AdminAccountOperationsService service;

    public AdminOperationLogController(AdminAccountOperationsService service) {
        this.service = service;
    }

    @GetMapping
    public ApplicationApiResponse<
            AdminAccountViews.Page<AdminAccountViews.OperationLogItem>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String actorType,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String result,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate begin,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end
    ) {
        return ApplicationApiResponse.success(
                service.logs(AdminAccountQueries.Logs.parse(
                        page, size, actorType, module, action, result, begin, end
                )),
                UUID.randomUUID().toString()
        );
    }
}
