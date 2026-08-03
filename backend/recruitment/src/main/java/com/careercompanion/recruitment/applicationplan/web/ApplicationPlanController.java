package com.careercompanion.recruitment.applicationplan.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.applicationplan.application.ApplicationPlanService;
import com.careercompanion.recruitment.applicationplan.application.ApplicationPlanViews;
import com.careercompanion.recruitment.job.web.JobApiResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequestMapping("/api/applicant/application-plans")
@RequirePermission(Permission.APPLICANT_SELF_MANAGE)
public class ApplicationPlanController {
    private final ApplicationPlanService service;

    public ApplicationPlanController(ApplicationPlanService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobApiResponse<ApplicationPlanViews.Detail> create(
            @RequestBody ApplicationPlanRequests.Create request) {
        return ok(service.create(applicantId(), request.jobId(), request.resumeId(),
                request.companyName(), request.positionTitle(), request.status(),
                request.remark(), request.reminderAt()));
    }

    @GetMapping
    public JobApiResponse<ApplicationPlanViews.Page> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return ok(service.list(applicantId(), page, size, status, keyword));
    }

    @GetMapping("/{id}")
    public JobApiResponse<ApplicationPlanViews.Detail> get(@PathVariable long id) {
        return ok(service.get(applicantId(), id));
    }

    @PutMapping("/{id}")
    public JobApiResponse<ApplicationPlanViews.Detail> update(
            @PathVariable long id,
            @RequestBody ApplicationPlanRequests.Update request) {
        return ok(service.update(applicantId(), id, request.resumeId(),
                request.companyName(), request.positionTitle(), request.status(),
                request.remark(), request.reminderAt(), request.version()));
    }

    @PutMapping("/{id}/status")
    public JobApiResponse<ApplicationPlanViews.Detail> updateStatus(
            @PathVariable long id,
            @RequestBody ApplicationPlanRequests.Status request) {
        return ok(service.updateStatus(
                applicantId(), id, request.status(), request.version()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, @RequestParam Integer version) {
        service.delete(applicantId(), id, version);
    }

    private long applicantId() {
        return PrincipalContext.require().principalId();
    }

    private <T> JobApiResponse<T> ok(T data) {
        return JobApiResponse.success(data, UUID.randomUUID().toString());
    }
}
