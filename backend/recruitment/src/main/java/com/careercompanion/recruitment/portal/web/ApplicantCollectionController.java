package com.careercompanion.recruitment.portal.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.job.web.JobApiResponse;
import com.careercompanion.recruitment.portal.application.ApplicantCollectionService;
import com.careercompanion.recruitment.portal.application.PublicPortalViews;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequestMapping("/api/applicant")
@RequirePermission(Permission.APPLICANT_SELF_MANAGE)
public class ApplicantCollectionController {
    private final ApplicantCollectionService service;

    public ApplicantCollectionController(ApplicantCollectionService service) {
        this.service = service;
    }

    @PutMapping("/collections/jobs/{jobId}")
    public JobApiResponse<PublicPortalViews.RelationStatus> collectJob(
            @PathVariable long jobId) {
        return ok(service.setJob(applicantId(), jobId, true));
    }

    @DeleteMapping("/collections/jobs/{jobId}")
    public JobApiResponse<PublicPortalViews.RelationStatus> uncollectJob(
            @PathVariable long jobId) {
        return ok(service.setJob(applicantId(), jobId, false));
    }

    @GetMapping("/collections/jobs/{jobId}")
    public JobApiResponse<PublicPortalViews.RelationStatus> jobStatus(
            @PathVariable long jobId) {
        return ok(service.jobStatus(applicantId(), jobId));
    }

    @PutMapping("/follows/companies/{companyId}")
    public JobApiResponse<PublicPortalViews.RelationStatus> followCompany(
            @PathVariable long companyId) {
        return ok(service.setCompany(applicantId(), companyId, true));
    }

    @DeleteMapping("/follows/companies/{companyId}")
    public JobApiResponse<PublicPortalViews.RelationStatus> unfollowCompany(
            @PathVariable long companyId) {
        return ok(service.setCompany(applicantId(), companyId, false));
    }

    @GetMapping("/follows/companies/{companyId}")
    public JobApiResponse<PublicPortalViews.RelationStatus> companyStatus(
            @PathVariable long companyId) {
        return ok(service.companyStatus(applicantId(), companyId));
    }

    @GetMapping("/collections/recent-count")
    public JobApiResponse<Integer> recentCount(
            @RequestParam(defaultValue = "2") int days) {
        return ok(service.recentCount(applicantId(), days));
    }

    @GetMapping("/collections/jobs")
    public JobApiResponse<PublicPortalViews.Page<PublicPortalViews.CollectedJob>> jobs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String companyScale,
            @RequestParam(required = false) String sort) {
        return ok(service.jobs(
                applicantId(), page, size, city, employmentType, companyScale, sort));
    }

    @GetMapping("/follows/companies")
    public JobApiResponse<PublicPortalViews.Page<PublicPortalViews.FollowedCompany>> companies(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String companyScale) {
        return ok(service.companies(
                applicantId(), page, size, city, employmentType, companyScale));
    }

    private long applicantId() {
        return PrincipalContext.require().principalId();
    }

    private <T> JobApiResponse<T> ok(T data) {
        return JobApiResponse.success(data, UUID.randomUUID().toString());
    }
}
