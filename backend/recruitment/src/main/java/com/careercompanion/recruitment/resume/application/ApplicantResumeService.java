package com.careercompanion.recruitment.resume.application;

import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.careercompanion.recruitment.resume.persistence.ApplicantResumeMapper;
import com.careercompanion.recruitment.resume.persistence.ResumeEducationRow;
import com.careercompanion.recruitment.resume.persistence.ResumeExperienceRow;
import com.careercompanion.recruitment.resume.persistence.ResumeInsertRow;
import com.careercompanion.recruitment.resume.persistence.ResumeSkillRow;
import com.careercompanion.recruitment.resume.persistence.ResumeSummaryRow;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Profile("identity")
public class ApplicantResumeService {

    private final ApplicantResumeMapper mapper;

    public ApplicantResumeService(ApplicantResumeMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public ResumePageView list(long applicantId, int page, int size) {
        long total = mapper.countByApplicantId(applicantId);
        long offset = (long) (page - 1) * size;
        List<ResumeSummaryView> items = offset >= total
                ? List.of()
                : mapper.findPage(applicantId, offset, size)
                        .stream()
                        .map(this::toSummary)
                        .toList();
        return new ResumePageView(items, page, size, total);
    }

    @Transactional(readOnly = true)
    public ResumeDetailView get(long applicantId, long resumeId) {
        ResumeSummaryRow row = mapper.findOwned(applicantId, resumeId);
        if (row == null) {
            throw ResumeException.notFound();
        }
        return toDetail(row);
    }

    @Transactional
    public ResumeDetailView create(long applicantId, ResumeContentCommand content) {
        ResumeInsertRow insert = new ResumeInsertRow(applicantId, content);
        if (mapper.insertResume(insert) != 1 || insert.getId() == null) {
            throw new IllegalStateException("Resume root insert did not return an identifier");
        }
        replaceChildren(insert.getId(), content);
        return getCreated(applicantId, insert.getId());
    }

    @Transactional
    public ResumeDetailView replace(
            long applicantId,
            long resumeId,
            long expectedVersion,
            ResumeContentCommand content
    ) {
        ResumeSummaryRow current = requireOwnedForUpdate(applicantId, resumeId);
        requireVersion(current, expectedVersion);
        int updated = mapper.replaceRoot(
                applicantId,
                resumeId,
                expectedVersion,
                content
        );
        if (updated != 1) {
            throw ResumeException.versionConflict();
        }
        mapper.deleteEducation(resumeId);
        mapper.deleteExperience(resumeId);
        mapper.deleteSkills(resumeId);
        replaceChildren(resumeId, content);
        return getCreated(applicantId, resumeId);
    }

    @Transactional
    public ResumeSummaryView changeStatus(
            long applicantId,
            long resumeId,
            ResumeStatus targetStatus,
            long expectedVersion
    ) {
        ResumeSummaryRow current = requireOwnedForUpdate(applicantId, resumeId);
        requireVersion(current, expectedVersion);
        if (current.defaultResume() && targetStatus != ResumeStatus.ACTIVE) {
            throw ResumeException.defaultStatusConflict();
        }
        if (!current.status().canTransitionTo(targetStatus)) {
            throw ResumeException.invalidTransition();
        }
        if (mapper.updateStatus(
                applicantId,
                resumeId,
                expectedVersion,
                targetStatus
        ) != 1) {
            throw ResumeException.versionConflict();
        }
        return toSummary(requireOwned(applicantId, resumeId));
    }

    @Transactional
    public ResumeSummaryView setDefault(
            long applicantId,
            long resumeId,
            long expectedVersion
    ) {
        List<ResumeSummaryRow> resumes = mapper.findAllOwnedForUpdate(applicantId);
        ResumeSummaryRow target = resumes.stream()
                .filter(row -> row.id() == resumeId)
                .findFirst()
                .orElseThrow(ResumeException::notFound);
        requireVersion(target, expectedVersion);
        if (target.status() != ResumeStatus.ACTIVE) {
            throw ResumeException.defaultRequiresActive();
        }
        mapper.clearOtherDefault(applicantId, resumeId);
        if (mapper.setDefault(applicantId, resumeId, expectedVersion) != 1) {
            throw ResumeException.versionConflict();
        }
        return toSummary(requireOwned(applicantId, resumeId));
    }

    @Transactional
    public void delete(long applicantId, long resumeId, long expectedVersion) {
        ResumeSummaryRow current = requireOwnedForUpdate(applicantId, resumeId);
        requireVersion(current, expectedVersion);
        if (mapper.deleteRoot(applicantId, resumeId, expectedVersion) != 1) {
            throw ResumeException.versionConflict();
        }
    }

    private void replaceChildren(long resumeId, ResumeContentCommand content) {
        for (int index = 0; index < content.education().size(); index++) {
            mapper.insertEducation(resumeId, content.education().get(index), index);
        }
        for (int index = 0; index < content.experience().size(); index++) {
            mapper.insertExperience(resumeId, content.experience().get(index), index);
        }
        for (int index = 0; index < content.skills().size(); index++) {
            mapper.insertSkill(resumeId, content.skills().get(index), index);
        }
    }

    private ResumeSummaryRow requireOwnedForUpdate(long applicantId, long resumeId) {
        ResumeSummaryRow row = mapper.findOwnedForUpdate(applicantId, resumeId);
        if (row == null) {
            throw ResumeException.notFound();
        }
        return row;
    }

    private ResumeSummaryRow requireOwned(long applicantId, long resumeId) {
        ResumeSummaryRow row = mapper.findOwned(applicantId, resumeId);
        if (row == null) {
            throw ResumeException.notFound();
        }
        return row;
    }

    private void requireVersion(ResumeSummaryRow row, long expectedVersion) {
        if (row.version() != expectedVersion) {
            throw ResumeException.versionConflict();
        }
    }

    private ResumeDetailView getCreated(long applicantId, long resumeId) {
        return toDetail(requireOwned(applicantId, resumeId));
    }

    private ResumeSummaryView toSummary(ResumeSummaryRow row) {
        return new ResumeSummaryView(
                row.id(),
                row.title(),
                row.description(),
                row.status(),
                row.defaultResume(),
                row.templateCode(),
                row.name(),
                row.phone(),
                row.email(),
                row.targetPosition(),
                row.avatarUrl(),
                row.completeness(),
                row.version(),
                row.createdAt(),
                row.updatedAt()
        );
    }

    private ResumeDetailView toDetail(ResumeSummaryRow row) {
        return new ResumeDetailView(
                row.id(),
                row.title(),
                row.description(),
                row.status(),
                row.defaultResume(),
                row.templateCode(),
                row.name(),
                row.phone(),
                row.email(),
                row.targetPosition(),
                row.avatarUrl(),
                row.completeness(),
                row.version(),
                row.createdAt(),
                row.updatedAt(),
                mapper.findEducation(row.id()).stream().map(this::toEducation).toList(),
                mapper.findExperience(row.id()).stream().map(this::toExperience).toList(),
                mapper.findSkills(row.id()).stream().map(this::toSkill).toList()
        );
    }

    private ResumeEducationView toEducation(ResumeEducationRow row) {
        return new ResumeEducationView(
                row.id(),
                row.schoolName(),
                row.majorName(),
                row.degree(),
                row.startMonth(),
                row.endMonth(),
                row.current(),
                row.description(),
                row.sortOrder()
        );
    }

    private ResumeExperienceView toExperience(ResumeExperienceRow row) {
        return new ResumeExperienceView(
                row.id(),
                row.companyName(),
                row.position(),
                row.employmentType(),
                row.startMonth(),
                row.endMonth(),
                row.current(),
                row.description(),
                row.sortOrder()
        );
    }

    private ResumeSkillView toSkill(ResumeSkillRow row) {
        return new ResumeSkillView(row.id(), row.name(), row.sortOrder());
    }
}
