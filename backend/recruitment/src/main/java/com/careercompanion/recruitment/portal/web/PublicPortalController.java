package com.careercompanion.recruitment.portal.web;

import com.careercompanion.framework.auth.PublicEndpoint;
import com.careercompanion.recruitment.job.web.JobApiResponse;
import com.careercompanion.recruitment.job.publicview.application.PublicJobPageView;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQuery;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQueryService;
import com.careercompanion.recruitment.portal.application.PublicPortalService;
import com.careercompanion.recruitment.portal.application.PublicPortalViews;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@Profile("identity")
@PublicEndpoint
public class PublicPortalController {
    private final PublicPortalService service;
    private final PublicJobQueryService jobService;

    public PublicPortalController(PublicPortalService service, PublicJobQueryService jobService) {
        this.service = service;
        this.jobService = jobService;
    }

    @GetMapping("/api/companies")
    public JobApiResponse<PublicPortalViews.Page<PublicPortalViews.CompanySummary>> companies(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String keywords,
            @RequestParam(required = false) String industry,
            @RequestParam(required = false) String city) {
        return ok(service.companies(page, size, keywords, industry, city));
    }

    @GetMapping("/api/companies/{companyId}")
    public JobApiResponse<PublicPortalViews.CompanyDetail> company(@PathVariable long companyId) {
        return ok(service.company(companyId));
    }

    @GetMapping("/api/companies/{companyId}/similar")
    public JobApiResponse<List<PublicPortalViews.CompanySummary>> similar(
            @PathVariable long companyId, @RequestParam(required = false) String limit) {
        return ok(service.similar(companyId, limit));
    }

    @GetMapping("/api/public-data/schools")
    public JobApiResponse<List<PublicPortalViews.School>> schools() {
        return ok(service.schools());
    }

    @GetMapping("/api/public-data/majors")
    public JobApiResponse<List<PublicPortalViews.MajorGroup>> majors() {
        return ok(service.majors());
    }

    @GetMapping("/api/public-data/school-blessings")
    public JobApiResponse<List<String>> blessings() {
        return ok(service.blessings());
    }

    @GetMapping("/api/public/home/testimonials")
    public JobApiResponse<List<PublicPortalViews.Testimonial>> testimonials() {
        return ok(service.testimonials());
    }

    @GetMapping("/api/public/home/jobs")
    public JobApiResponse<List<com.careercompanion.recruitment.job.publicview.application.PublicJobSummaryView>> jobs(
            @RequestParam(defaultValue = "HOT") String tab,
            @RequestParam(defaultValue = "6") String size) {
        String sort = switch (tab.trim().toUpperCase()) {
            case "HOT" -> "HOT";
            case "NEW" -> "NEWEST";
            case "HIGH" -> "SALARY_DESC";
            default -> throw com.careercompanion.recruitment.portal.application.PublicPortalException.validation();
        };
        PublicJobPageView page = jobService.list(PublicJobQuery.parse(
                "1", size, null, null, null, null, null,
                null, null, null, null, sort));
        return ok(page.items());
    }

    @GetMapping("/api/public/home/companies")
    public JobApiResponse<List<PublicPortalViews.CompanySummary>> homeCompanies(
            @RequestParam(defaultValue = "6") String size) {
        return ok(service.homeCompanies(size));
    }

    @GetMapping("/api/public/home/stats")
    public JobApiResponse<PublicPortalViews.Stats> stats() {
        return ok(service.stats());
    }

    @GetMapping("/api/public/home/categories")
    public JobApiResponse<List<PublicPortalViews.Count>> categories(
            @RequestParam(defaultValue = "8") String limit) {
        return ok(service.categories(limit));
    }

    @GetMapping("/api/public/home/hot-tags")
    public JobApiResponse<List<String>> hotTags(
            @RequestParam(defaultValue = "5") String limit) {
        return ok(service.hotTags(limit));
    }

    private <T> JobApiResponse<T> ok(T data) {
        return JobApiResponse.success(data, UUID.randomUUID().toString());
    }
}
