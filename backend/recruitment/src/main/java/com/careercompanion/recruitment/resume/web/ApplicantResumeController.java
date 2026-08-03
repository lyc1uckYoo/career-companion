package com.careercompanion.recruitment.resume.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.resume.application.ApplicantResumeService;
import com.careercompanion.recruitment.resume.application.ResumeDetailView;
import com.careercompanion.recruitment.resume.application.ResumePageView;
import com.careercompanion.recruitment.resume.application.ResumeSummaryView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@Profile("identity")
@RequestMapping("/api/applicant/resumes")
@RequirePermission(Permission.APPLICANT_SELF_MANAGE)
public class ApplicantResumeController {

    private final ApplicantResumeService service;

    public ApplicantResumeController(ApplicantResumeService service) {
        this.service = service;
    }

    @GetMapping
    public ResumePageView list(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(20) int size
    ) {
        return service.list(principalId(), page, size);
    }

    @PostMapping
    public ResponseEntity<ResumeDetailView> create(
            @Valid @RequestBody ResumeCreateRequest request
    ) {
        ResumeDetailView created = service.create(principalId(), request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{resumeId}")
    public ResumeDetailView get(
            @PathVariable @Positive long resumeId
    ) {
        return service.get(principalId(), resumeId);
    }

    @PutMapping("/{resumeId}")
    public ResumeDetailView replace(
            @PathVariable @Positive long resumeId,
            @Valid @RequestBody ResumeReplaceRequest request
    ) {
        return service.replace(
                principalId(),
                resumeId,
                request.version(),
                request.toCommand()
        );
    }

    @PatchMapping("/{resumeId}/status")
    public ResumeSummaryView changeStatus(
            @PathVariable @Positive long resumeId,
            @Valid @RequestBody ResumeStatusUpdateRequest request
    ) {
        return service.changeStatus(
                principalId(),
                resumeId,
                request.status(),
                request.version()
        );
    }

    @PutMapping("/{resumeId}/default")
    public ResumeSummaryView setDefault(
            @PathVariable @Positive long resumeId,
            @Valid @RequestBody ResumeDefaultUpdateRequest request
    ) {
        return service.setDefault(principalId(), resumeId, request.version());
    }

    @DeleteMapping("/{resumeId}")
    public ResponseEntity<Void> delete(
            @PathVariable @Positive long resumeId,
            @RequestParam @PositiveOrZero long version
    ) {
        service.delete(principalId(), resumeId, version);
        return ResponseEntity.noContent().build();
    }

    private long principalId() {
        return PrincipalContext.require().principalId();
    }
}
