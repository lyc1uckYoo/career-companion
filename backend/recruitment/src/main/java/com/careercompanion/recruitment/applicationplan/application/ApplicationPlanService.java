package com.careercompanion.recruitment.applicationplan.application;

import com.careercompanion.recruitment.applicationplan.persistence.ApplicationPlanMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
@Profile("identity")
public class ApplicationPlanService {
    private static final Set<String> STATUSES = Set.of("PLANNED", "SUBMITTED");

    private final ApplicationPlanMapper mapper;

    public ApplicationPlanService(ApplicationPlanMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional
    public ApplicationPlanViews.Detail create(long applicantId, Long jobId, Long resumeId,
                                              String companyName, String positionTitle,
                                              String status, String remark, Instant reminderAt) {
        ResolvedTarget target = resolveTarget(jobId, companyName, positionTitle);
        requireOwnedResume(applicantId, resumeId);
        var plan = new ApplicationPlanMapper.NewPlan();
        plan.applicantId = applicantId;
        plan.companyId = target.companyId();
        plan.jobId = jobId;
        plan.resumeId = resumeId;
        plan.companyName = target.companyName();
        plan.positionTitle = target.positionTitle();
        plan.status = status == null || status.isBlank() ? "PLANNED" : status(status);
        plan.remark = text(remark, 500, false);
        plan.reminderAt = reminderAt;
        try {
            mapper.insert(plan);
        } catch (DuplicateKeyException exception) {
            throw ApplicationPlanException.duplicate();
        }
        return requireOwned(applicantId, plan.id);
    }

    @Transactional(readOnly = true)
    public ApplicationPlanViews.Page list(long applicantId, int page, int size,
                                          String status, String keyword) {
        if (page < 1 || size < 1 || size > 100) {
            throw ApplicationPlanException.validation();
        }
        String normalizedStatus = optionalStatus(status);
        String normalizedKeyword = text(keyword, 100, false);
        return new ApplicationPlanViews.Page(
                mapper.list(applicantId, normalizedStatus, normalizedKeyword,
                        size, (page - 1) * size),
                page, size, mapper.count(applicantId, normalizedStatus, normalizedKeyword));
    }

    @Transactional(readOnly = true)
    public ApplicationPlanViews.Detail get(long applicantId, long id) {
        return requireOwned(applicantId, id);
    }

    @Transactional
    public ApplicationPlanViews.Detail update(long applicantId, long id, Long resumeId,
                                              String companyName, String positionTitle,
                                              String status, String remark, Instant reminderAt,
                                              Integer version) {
        ApplicationPlanViews.Detail current = requireOwned(applicantId, id);
        requireVersion(version);
        requireOwnedResume(applicantId, resumeId);
        String resolvedCompany = current.jobId() == null
                ? text(companyName, 100, true) : current.companyName();
        String resolvedPosition = current.jobId() == null
                ? text(positionTitle, 100, true) : current.positionTitle();
        if (mapper.update(applicantId, id, resumeId, resolvedCompany, resolvedPosition,
                status(status), text(remark, 500, false), reminderAt, version) == 0) {
            throw ApplicationPlanException.versionConflict();
        }
        return requireOwned(applicantId, id);
    }

    @Transactional
    public ApplicationPlanViews.Detail updateStatus(long applicantId, long id,
                                                    String status, Integer version) {
        requireOwned(applicantId, id);
        requireVersion(version);
        if (mapper.updateStatus(applicantId, id, status(status), version) == 0) {
            throw ApplicationPlanException.versionConflict();
        }
        return requireOwned(applicantId, id);
    }

    @Transactional
    public void delete(long applicantId, long id, Integer version) {
        requireOwned(applicantId, id);
        requireVersion(version);
        if (mapper.delete(applicantId, id, version) == 0) {
            throw ApplicationPlanException.versionConflict();
        }
    }

    private ResolvedTarget resolveTarget(Long jobId, String companyName, String positionTitle) {
        if (jobId == null) {
            return new ResolvedTarget(
                    null, text(companyName, 100, true), text(positionTitle, 100, true));
        }
        ApplicationPlanMapper.LinkedJob job = mapper.findVisibleJob(jobId);
        if (job == null) {
            throw ApplicationPlanException.targetNotFound();
        }
        return new ResolvedTarget(job.companyId(), job.companyName(), job.positionTitle());
    }

    private void requireOwnedResume(long applicantId, Long resumeId) {
        if (resumeId != null && !mapper.ownsResume(applicantId, resumeId)) {
            throw ApplicationPlanException.targetNotFound();
        }
    }

    private ApplicationPlanViews.Detail requireOwned(long applicantId, long id) {
        ApplicationPlanViews.Detail plan = mapper.findOwned(applicantId, id);
        if (plan == null) {
            throw ApplicationPlanException.notFound();
        }
        return plan;
    }

    private void requireVersion(Integer version) {
        if (version == null || version < 0) {
            throw ApplicationPlanException.validation();
        }
    }

    private String status(String value) {
        String normalized = text(value, 16, true).toUpperCase();
        if (!STATUSES.contains(normalized)) {
            throw ApplicationPlanException.validation();
        }
        return normalized;
    }

    private String optionalStatus(String value) {
        return value == null || value.isBlank() ? null : status(value);
    }

    private String text(String value, int maxCodePoints, boolean required) {
        if (value == null || value.isBlank()) {
            if (required) {
                throw ApplicationPlanException.validation();
            }
            return null;
        }
        String normalized = value.trim();
        if (normalized.codePointCount(0, normalized.length()) > maxCodePoints) {
            throw ApplicationPlanException.validation();
        }
        return normalized;
    }

    private record ResolvedTarget(Long companyId, String companyName, String positionTitle) {
    }
}
