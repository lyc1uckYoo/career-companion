package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.resume.application.ApplicantResumeService;
import com.careercompanion.recruitment.resume.application.ResumeDetailView;
import com.careercompanion.recruitment.resume.application.ResumeEducationView;
import com.careercompanion.recruitment.resume.application.ResumeExperienceView;
import com.careercompanion.recruitment.resume.application.ResumePageView;
import com.careercompanion.recruitment.resume.application.ResumeSkillView;
import com.careercompanion.recruitment.resume.application.ResumeSummaryView;
import com.careercompanion.recruitment.resume.domain.EmploymentType;
import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NanaResumeProfileToolTest {

    @Test
    void buildsJobRecommendationProfileFromOwnedDefaultResume() {
        ApplicantResumeService resumeService =
                mock(ApplicantResumeService.class);
        ResumeSummaryView summary = summary(42L, true);
        when(resumeService.list(991L, 1, 20))
                .thenReturn(new ResumePageView(
                        List.of(summary),
                        1,
                        20,
                        1
                ));
        when(resumeService.get(991L, 42L))
                .thenReturn(detail());
        ObjectMapper objectMapper = new ObjectMapper();
        NanaResumeProfileTool tool = new NanaResumeProfileTool(
                resumeService,
                new NanaResumeSelector(resumeService),
                objectMapper
        );

        NanaToolResult result = tool.execute(
                principal(),
                new NanaToolCall(
                        "resume_profile",
                        "{}",
                        "trace-profile"
                )
        );

        assertThat(result.status()).isEqualTo("SUCCESS");
        assertThat(result.data()).isInstanceOfSatisfying(
                NanaResumeProfileTool.ResumeProfileData.class,
                data -> {
                    assertThat(data.targetPosition())
                            .isEqualTo("Java 后端开发");
                    assertThat(data.skills())
                            .containsExactly(
                                    "Java",
                                    "Spring Boot",
                                    "MySQL"
                            );
                    assertThat(data.education())
                            .extracting(
                                    NanaResumeProfileTool.Education::degree
                            )
                            .containsExactly("BACHELOR");
                    assertThat(data.selectionRequired()).isFalse();
                }
        );
        assertThat(tool.modelInstruction())
                .contains(
                        "targetPosition",
                        "preferredSkills",
                        "不要传 city"
                );
    }

    @Test
    void asksForResumeChoiceInsteadOfGuessing() {
        ApplicantResumeService resumeService =
                mock(ApplicantResumeService.class);
        when(resumeService.list(991L, 1, 20))
                .thenReturn(new ResumePageView(
                        List.of(
                                summary(42L, false),
                                new ResumeSummaryView(
                                        43L,
                                        "算法求职简历",
                                        "",
                                        ResumeStatus.ACTIVE,
                                        false,
                                        ResumeTemplateCode.BASIC_01,
                                        "测试用户",
                                        "",
                                        "",
                                        "算法工程师",
                                        null,
                                        80,
                                        1,
                                        LocalDateTime.now(),
                                        LocalDateTime.now()
                                )
                        ),
                        1,
                        20,
                        2
                ));
        NanaResumeProfileTool tool = new NanaResumeProfileTool(
                resumeService,
                new NanaResumeSelector(resumeService),
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                principal(),
                new NanaToolCall(
                        "resume_profile",
                        "{}",
                        "trace-choice"
                )
        );

        assertThat(result.data()).isInstanceOfSatisfying(
                NanaResumeProfileTool.ResumeProfileData.class,
                data -> {
                    assertThat(data.selectionRequired()).isTrue();
                    assertThat(data.options()).hasSize(2);
                }
        );
        assertThat(tool.suggestions(principal(), result))
                .extracting(NanaToolSuggestion::label)
                .containsExactly(
                        "按「Java 求职简历」推荐",
                        "按「算法求职简历」推荐"
                );
    }

    private AuthenticatedPrincipal principal() {
        return new AuthenticatedPrincipal(
                991L,
                PrincipalType.USER,
                "demo",
                List.of("USER")
        );
    }

    private ResumeSummaryView summary(
            long id,
            boolean defaultResume
    ) {
        return new ResumeSummaryView(
                id,
                "Java 求职简历",
                "",
                ResumeStatus.ACTIVE,
                defaultResume,
                ResumeTemplateCode.BASIC_01,
                "测试用户",
                "",
                "",
                "Java 后端开发",
                null,
                90,
                1,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private ResumeDetailView detail() {
        return new ResumeDetailView(
                42L,
                "Java 求职简历",
                "",
                ResumeStatus.ACTIVE,
                true,
                ResumeTemplateCode.BASIC_01,
                "测试用户",
                "",
                "",
                "Java 后端开发",
                null,
                90,
                1,
                LocalDateTime.now(),
                LocalDateTime.now(),
                List.of(new ResumeEducationView(
                        1L,
                        "华南理工大学",
                        "计算机科学",
                        "BACHELOR",
                        "2022-09",
                        "2026-06",
                        false,
                        "",
                        0
                )),
                List.of(new ResumeExperienceView(
                        2L,
                        "示例科技",
                        "Java 后端实习生",
                        EmploymentType.INTERNSHIP,
                        "2025-01",
                        "2025-06",
                        false,
                        "",
                        0
                )),
                List.of(
                        new ResumeSkillView(3L, "Java", 0),
                        new ResumeSkillView(
                                4L,
                                "Spring Boot",
                                1
                        ),
                        new ResumeSkillView(5L, "MySQL", 2)
                )
        );
    }
}
