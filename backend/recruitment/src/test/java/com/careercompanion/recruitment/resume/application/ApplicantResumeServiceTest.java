package com.careercompanion.recruitment.resume.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.resume.domain.EmploymentType;
import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;
import com.careercompanion.recruitment.resume.persistence.ApplicantResumeMapper;
import com.careercompanion.recruitment.resume.persistence.ResumeInsertRow;
import com.careercompanion.recruitment.resume.persistence.ResumeSummaryRow;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicantResumeServiceTest {

    private static final long APPLICANT_ID = 1001L;
    private static final long RESUME_ID = 7001L;

    private final ApplicantResumeMapper mapper = mock(ApplicantResumeMapper.class);
    private final ApplicantResumeService service = new ApplicantResumeService(mapper);

    @Test
    void createsDraftRootAndOrderedChildren() {
        ResumeContentCommand content = content();
        doAnswer(invocation -> {
            ResumeInsertRow row = invocation.getArgument(0);
            row.setId(RESUME_ID);
            return 1;
        }).when(mapper).insertResume(any(ResumeInsertRow.class));
        when(mapper.findOwned(APPLICANT_ID, RESUME_ID))
                .thenReturn(summary(ResumeStatus.DRAFT, false, 0));
        when(mapper.findEducation(RESUME_ID)).thenReturn(List.of());
        when(mapper.findExperience(RESUME_ID)).thenReturn(List.of());
        when(mapper.findSkills(RESUME_ID)).thenReturn(List.of());

        ResumeDetailView created = service.create(APPLICANT_ID, content);

        assertThat(created.status()).isEqualTo(ResumeStatus.DRAFT);
        assertThat(created.defaultResume()).isFalse();
        assertThat(created.version()).isZero();
        verify(mapper).insertEducation(RESUME_ID, content.education().get(0), 0);
        verify(mapper).insertExperience(RESUME_ID, content.experience().get(0), 0);
        verify(mapper).insertSkill(RESUME_ID, "Java", 0);
        verify(mapper).insertSkill(RESUME_ID, "Spring Boot", 1);
    }

    @Test
    void rejectsStaleReplaceBeforeTouchingRootOrChildren() {
        when(mapper.findOwnedForUpdate(APPLICANT_ID, RESUME_ID))
                .thenReturn(summary(ResumeStatus.DRAFT, false, 2));

        assertThatThrownBy(() ->
                service.replace(APPLICANT_ID, RESUME_ID, 1, content()))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo("RESUME_VERSION_CONFLICT"));

        verify(mapper, never()).replaceRoot(
                APPLICANT_ID,
                RESUME_ID,
                1,
                content()
        );
        verify(mapper, never()).deleteEducation(RESUME_ID);
        verify(mapper, never()).deleteExperience(RESUME_ID);
        verify(mapper, never()).deleteSkills(RESUME_ID);
    }

    @Test
    void preventsDefaultResumeFromLeavingActiveStatus() {
        when(mapper.findOwnedForUpdate(APPLICANT_ID, RESUME_ID))
                .thenReturn(summary(ResumeStatus.ACTIVE, true, 3));

        assertThatThrownBy(() ->
                service.changeStatus(
                        APPLICANT_ID,
                        RESUME_ID,
                        ResumeStatus.ARCHIVED,
                        3
                ))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code())
                                .isEqualTo("RESUME_DEFAULT_STATUS_CONFLICT"));

        verify(mapper, never()).updateStatus(
                APPLICANT_ID,
                RESUME_ID,
                3,
                ResumeStatus.ARCHIVED
        );
    }

    @Test
    void switchesDefaultAfterLockingApplicantCollection() {
        ResumeSummaryRow previous = new ResumeSummaryRow(
                7000,
                APPLICANT_ID,
                "旧默认",
                null,
                ResumeStatus.ACTIVE,
                true,
                ResumeTemplateCode.BASIC_01,
                "求职者",
                "13800000000",
                "old@example.test",
                null,
                null,
                30,
                5,
                now(),
                now()
        );
        ResumeSummaryRow target = summary(ResumeStatus.ACTIVE, false, 2);
        when(mapper.findAllOwnedForUpdate(APPLICANT_ID))
                .thenReturn(List.of(previous, target));
        when(mapper.setDefault(APPLICANT_ID, RESUME_ID, 2)).thenReturn(1);
        when(mapper.findOwned(APPLICANT_ID, RESUME_ID))
                .thenReturn(summary(ResumeStatus.ACTIVE, true, 3));

        ResumeSummaryView result = service.setDefault(APPLICANT_ID, RESUME_ID, 2);

        assertThat(result.defaultResume()).isTrue();
        assertThat(result.version()).isEqualTo(3);
        verify(mapper).clearOtherDefault(APPLICANT_ID, RESUME_ID);
        verify(mapper).setDefault(APPLICANT_ID, RESUME_ID, 2);
    }

    @Test
    void hidesWhetherForeignResumeExists() {
        when(mapper.findOwnedForUpdate(APPLICANT_ID, RESUME_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.delete(APPLICANT_ID, RESUME_ID, 0))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo("RESUME_NOT_FOUND"));

        verify(mapper, never()).deleteRoot(APPLICANT_ID, RESUME_ID, 0);
    }

    private ResumeContentCommand content() {
        return new ResumeContentCommand(
                "后端简历",
                "说明",
                ResumeTemplateCode.BASIC_01,
                "求职者",
                "13800000000",
                "person@example.test",
                "Java 后端",
                null,
                List.of(new ResumeEducationCommand(
                        "示例大学",
                        "计算机",
                        "本科",
                        "2022-09",
                        "2026-06",
                        false,
                        null
                )),
                List.of(new ResumeExperienceCommand(
                        "示例公司",
                        "开发工程师",
                        EmploymentType.FULL_TIME,
                        "2025-01",
                        null,
                        true,
                        null
                )),
                List.of("Java", "Spring Boot")
        );
    }

    private ResumeSummaryRow summary(
            ResumeStatus status,
            boolean defaultResume,
            long version
    ) {
        return new ResumeSummaryRow(
                RESUME_ID,
                APPLICANT_ID,
                "后端简历",
                "说明",
                status,
                defaultResume,
                ResumeTemplateCode.BASIC_01,
                "求职者",
                "13800000000",
                "person@example.test",
                "Java 后端",
                null,
                100,
                version,
                now(),
                now()
        );
    }

    private LocalDateTime now() {
        return LocalDateTime.of(2026, 7, 27, 12, 0);
    }
}
