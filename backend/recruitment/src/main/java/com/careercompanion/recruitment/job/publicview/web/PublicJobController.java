package com.careercompanion.recruitment.job.publicview.web;

import com.careercompanion.framework.auth.PublicEndpoint;
import com.careercompanion.framework.web.ApiErrorResponse;
import com.careercompanion.recruitment.job.publicview.application.PublicJobDetailView;
import com.careercompanion.recruitment.job.publicview.application.PublicJobException;
import com.careercompanion.recruitment.job.publicview.application.PublicJobPageView;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQuery;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQueryService;
import com.careercompanion.recruitment.job.web.JobApiResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@Profile("identity")
@PublicEndpoint
@RequestMapping("/api/jobs")
public class PublicJobController {

    private final PublicJobQueryService service;

    public PublicJobController(PublicJobQueryService service) {
        this.service = service;
    }

    @GetMapping
    public JobApiResponse<PublicJobPageView> list(
            @RequestParam(defaultValue = "1") String page,
            @RequestParam(defaultValue = "20") String size,
            @RequestParam(required = false) String keywords,
            @RequestParam(required = false) List<String> city,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) String salaryMin,
            @RequestParam(required = false) String salaryMax,
            @RequestParam(required = false) String education,
            @RequestParam(required = false) String company,
            @RequestParam(required = false) List<String> employmentType,
            @RequestParam(required = false) String experience,
            @RequestParam(defaultValue = "NEWEST") String sort
    ) {
        String traceId = traceId();
        PublicJobPageView result = service.list(PublicJobQuery.parse(
                page,
                size,
                keywords,
                city,
                skills,
                salaryMin,
                salaryMax,
                education,
                company,
                employmentType,
                experience,
                sort
        ));
        return JobApiResponse.success(result, traceId);
    }

    @GetMapping("/{jobId}")
    public JobApiResponse<PublicJobDetailView> get(
            @PathVariable long jobId
    ) {
        String traceId = traceId();
        return JobApiResponse.success(service.get(jobId), traceId);
    }

    @GetMapping("/{jobId}/related")
    public JobApiResponse<List<com.careercompanion.recruitment.job.publicview.application.PublicJobSummaryView>> related(
            @PathVariable long jobId,
            @RequestParam(defaultValue = "4") int limit) {
        return JobApiResponse.success(service.related(jobId, limit), traceId());
    }

    @GetMapping("/options")
    public JobApiResponse<List<com.careercompanion.recruitment.job.publicview.application.PublicJobOptionView>> options(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String keywords,
            @RequestParam(defaultValue = "20") int limit) {
        return JobApiResponse.success(service.options(companyId, keywords, limit), traceId());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleMalformedRequest(
            MethodArgumentTypeMismatchException ignored
    ) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "JOB_VALIDATION_FAILED",
                "Public job query is invalid",
                traceId(),
                Map.of()
        ));
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }
}
