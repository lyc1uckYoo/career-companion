package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.ai.application.AiViews;
import com.careercompanion.recruitment.ai.application.CareerAiService;
import com.careercompanion.recruitment.resume.application.ApplicantResumeService;
import com.careercompanion.recruitment.resume.application.ResumePageView;
import com.careercompanion.recruitment.resume.application.ResumeSummaryView;
import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NanaResumeDiagnosisToolTest {

    @Test
    void diagnosesOwnedDefaultResumeWithoutRequiringInternalId() {
        ApplicantResumeService resumeService =
                mock(ApplicantResumeService.class);
        CareerAiService careerAiService =
                mock(CareerAiService.class);
        ResumeSummaryView resume = resume(42L, "Java 求职简历", true);
        when(resumeService.list(991L, 1, 20))
                .thenReturn(new ResumePageView(
                        List.of(resume),
                        1,
                        20,
                        1
                ));
        when(careerAiService.diagnoseNow(991L, 42L))
                .thenReturn(new AiViews.Diagnosis(
                        "## 综合评分\n\n82 分\n\n## 修改建议\n\n补充量化成果。"
                ));
        NanaResumeDiagnosisTool tool = new NanaResumeDiagnosisTool(
                resumeService,
                careerAiService,
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                principal(PrincipalType.USER),
                new NanaToolCall(
                        "resume_diagnosis",
                        "{}",
                        "trace-resume"
                )
        );

        assertThat(result.status()).isEqualTo("SUCCESS");
        assertThat(result.data())
                .isInstanceOfSatisfying(
                        NanaResumeDiagnosisTool.ResumeDiagnosisData.class,
                        data -> {
                            assertThat(data.resumeId()).isEqualTo(42L);
                            assertThat(data.resumeTitle())
                                    .isEqualTo("Java 求职简历");
                            assertThat(data.markdown())
                                    .contains("综合评分", "补充量化成果");
                            assertThat(data.selectionRequired()).isFalse();
                        }
                );
        assertThat(tool.suggestions(
                principal(PrincipalType.USER),
                result
        )).extracting(NanaToolSuggestion::id)
                .containsExactly(
                        "edit-diagnosed-resume",
                        "find-jobs-from-resume",
                        "preview-diagnosed-resume"
                );
        verify(careerAiService).diagnoseNow(991L, 42L);
    }

    @Test
    void returnsClickableChoicesWhenNoDefaultResumeExists() {
        ApplicantResumeService resumeService =
                mock(ApplicantResumeService.class);
        CareerAiService careerAiService =
                mock(CareerAiService.class);
        ResumeSummaryView javaResume =
                resume(42L, "Java 求职简历", false);
        ResumeSummaryView algorithmResume =
                resume(43L, "算法求职简历", false);
        when(resumeService.list(991L, 1, 20))
                .thenReturn(new ResumePageView(
                        List.of(
                                javaResume,
                                algorithmResume
                        ),
                        1,
                        20,
                        2
                ));
        NanaResumeDiagnosisTool tool = new NanaResumeDiagnosisTool(
                resumeService,
                careerAiService,
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                principal(PrincipalType.USER),
                new NanaToolCall(
                        "resume_diagnosis",
                        "{}",
                        "trace-resume"
                )
        );

        assertThat(result.data())
                .isInstanceOfSatisfying(
                        NanaResumeDiagnosisTool.ResumeDiagnosisData.class,
                        data -> {
                            assertThat(data.selectionRequired()).isTrue();
                            assertThat(data.options())
                                    .extracting(
                                            NanaResumeDiagnosisTool
                                                    .ResumeChoice::title
                                    )
                                    .containsExactly(
                                            "Java 求职简历",
                                            "算法求职简历"
                                    );
                        }
                );
        assertThat(tool.suggestions(
                principal(PrincipalType.USER),
                result
        )).extracting(NanaToolSuggestion::label)
                .containsExactly(
                        "诊断「Java 求职简历」",
                        "诊断「算法求职简历」"
                );
    }

    @Test
    void refusesResumeAccessForNonApplicantPrincipal() {
        NanaResumeDiagnosisTool tool = new NanaResumeDiagnosisTool(
                mock(ApplicantResumeService.class),
                mock(CareerAiService.class),
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                principal(PrincipalType.ENTERPRISE),
                new NanaToolCall(
                        "resume_diagnosis",
                        "{}",
                        "trace-resume"
                )
        );

        assertThat(result.status()).isEqualTo("ERROR");
        assertThat(result.errorCode())
                .isEqualTo("NANA_RESUME_USER_REQUIRED");
    }

    private ResumeSummaryView resume(
            long id,
            String title,
            boolean defaultResume
    ) {
        ResumeSummaryView resume = mock(ResumeSummaryView.class);
        when(resume.id()).thenReturn(id);
        when(resume.title()).thenReturn(title);
        when(resume.status()).thenReturn(ResumeStatus.ACTIVE);
        when(resume.defaultResume()).thenReturn(defaultResume);
        when(resume.completeness()).thenReturn(80);
        return resume;
    }

    private AuthenticatedPrincipal principal(PrincipalType type) {
        return new AuthenticatedPrincipal(
                991L,
                type,
                "demo",
                List.of(type.name())
        );
    }
}
