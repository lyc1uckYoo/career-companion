package com.careercompanion.recruitment.resume.domain;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.resume.application.ResumeContentCommand;
import com.careercompanion.recruitment.resume.application.ResumeEducationCommand;
import com.careercompanion.recruitment.resume.application.ResumeExperienceCommand;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResumeRulesTest {

    @Test
    void calculatesCompletenessFromServerOwnedRules() {
        assertThat(ResumeCompleteness.calculate(
                "姓名",
                "13800000000",
                "person@example.test",
                "Java 工程师",
                1,
                1,
                1
        )).isEqualTo(100);
        assertThat(ResumeCompleteness.calculate(
                "姓名",
                "13800000000",
                "person@example.test",
                null,
                0,
                0,
                0
        )).isEqualTo(30);
    }

    @Test
    void enforcesSemanticStatusTransitions() {
        assertThat(ResumeStatus.DRAFT.canTransitionTo(ResumeStatus.ACTIVE)).isTrue();
        assertThat(ResumeStatus.ACTIVE.canTransitionTo(ResumeStatus.ARCHIVED)).isTrue();
        assertThat(ResumeStatus.ARCHIVED.canTransitionTo(ResumeStatus.DRAFT)).isTrue();
        assertThat(ResumeStatus.ARCHIVED.canTransitionTo(ResumeStatus.ACTIVE)).isFalse();
        assertThat(ResumeStatus.ACTIVE.canTransitionTo(ResumeStatus.ACTIVE)).isFalse();
    }

    @Test
    void normalizesContentAndDeduplicatesSkillsIgnoringCase() {
        ResumeContentCommand command = new ResumeContentCommand(
                "  后端简历  ",
                " ",
                ResumeTemplateCode.BASIC_01,
                "  求职者  ",
                "+8613800000001",
                " PERSON@EXAMPLE.TEST ",
                " Java 后端 ",
                "",
                List.of(education("2022-09", "2026-06", false)),
                List.of(experience("2025-01", null, true)),
                List.of(" Java ", "java", "Spring Boot")
        );

        assertThat(command.title()).isEqualTo("后端简历");
        assertThat(command.description()).isNull();
        assertThat(command.email()).isEqualTo("person@example.test");
        assertThat(command.avatarUrl()).isNull();
        assertThat(command.skills()).containsExactly("Java", "Spring Boot");
        assertThat(command.completeness()).isEqualTo(100);
    }

    @Test
    void rejectsCurrentOrReversedPeriods() {
        assertThatThrownBy(() -> education("2022-09", "2026-06", true))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo("VALIDATION_FAILED"));
        assertThatThrownBy(() -> experience("2026-01", "2025-12", false))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo("VALIDATION_FAILED"));
    }

    private ResumeEducationCommand education(
            String startMonth,
            String endMonth,
            boolean current
    ) {
        return new ResumeEducationCommand(
                "示例大学",
                "计算机",
                "本科",
                startMonth,
                endMonth,
                current,
                null
        );
    }

    private ResumeExperienceCommand experience(
            String startMonth,
            String endMonth,
            boolean current
    ) {
        return new ResumeExperienceCommand(
                "示例公司",
                "开发工程师",
                EmploymentType.FULL_TIME,
                startMonth,
                endMonth,
                current,
                null
        );
    }
}
