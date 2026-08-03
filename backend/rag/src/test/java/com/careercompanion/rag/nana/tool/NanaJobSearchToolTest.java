package com.careercompanion.rag.nana.tool;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.publicview.application.PublicJobDetailView;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQuery;
import com.careercompanion.recruitment.job.publicview.application.PublicJobQueryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NanaJobSearchToolTest {

    @Test
    void treatsKnownSkillsAsPreferencesAndRanksAcrossFullJobText() {
        PublicJobQueryService queryService =
                mock(PublicJobQueryService.class);
        when(queryService.matchingCandidates(any())).thenReturn(List.of(
                javaJob(),
                pythonRequirementsJob(),
                offDirectionJavaJob(),
                unrelatedJob()
        ));
        NanaJobSearchTool tool = new NanaJobSearchTool(
                queryService,
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                principal(),
                new NanaToolCall(
                        "job_search",
                        """
                        {
                          "keywords":"backend or DevOps jobs",
                          "preferredSkills":["JAVA","Python"],
                          "city":"杭州",
                          "education":"本科",
                          "educationMode":"QUALIFIED",
                          "page":1,
                          "size":5
                        }
                        """,
                        "trace-node-1"
                )
        );

        assertThat(result.status()).isEqualTo("SUCCESS");
        NanaJobSearchTool.JobSearchData data =
                (NanaJobSearchTool.JobSearchData) result.data();
        assertThat(data.total()).isEqualTo(2);
        assertThat(data.items())
                .extracting(NanaJobSearchTool.MatchedJob::jobId)
                .containsExactly(31221L, 31003L);
        assertThat(data.items().get(0).matchedSkills())
                .containsExactly("Python");
        assertThat(data.items().get(1).matchedSkills())
                .containsExactly("JAVA");
        assertThat(data.items().get(0).matchReasons())
                .contains("任职要求提到 Python");
        assertThat(data.items().get(0).requirementsExcerpt())
                .contains("Python");
        assertThat(data.interpretation().skillMode())
                .isEqualTo("ANY_PREFERENCE");

        ArgumentCaptor<PublicJobQuery> query =
                ArgumentCaptor.forClass(PublicJobQuery.class);
        verify(queryService, org.mockito.Mockito.atLeast(3))
                .matchingCandidates(query.capture());
        assertThat(query.getAllValues())
                .allSatisfy(value -> {
                    assertThat(value.skills()).isEmpty();
                    assertThat(value.cities())
                            .containsExactly("杭州");
                    assertThat(value.education()).isNull();
                });
        assertThat(query.getAllValues())
                .extracting(PublicJobQuery::keywords)
                .contains(
                        null,
                        "backend",
                        "DevOps",
                        "JAVA",
                        "Python"
                )
                .doesNotContain("or", "jobs");
    }

    @Test
    void keepsExplicitRequiredSkillsAsAllMatch() {
        PublicJobQueryService queryService =
                mock(PublicJobQueryService.class);
        when(queryService.matchingCandidates(any())).thenReturn(List.of(
                javaJob(),
                pythonRequirementsJob()
        ));
        NanaJobSearchTool tool = new NanaJobSearchTool(
                queryService,
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                principal(),
                new NanaToolCall(
                        "job_search",
                        """
                        {"requiredSkills":["Java","Python"],"size":5}
                        """,
                        "trace-node-required"
                )
        );

        NanaJobSearchTool.JobSearchData data =
                (NanaJobSearchTool.JobSearchData) result.data();
        assertThat(data.items()).isEmpty();
        assertThat(data.interpretation().skillMode())
                .isEqualTo("ALL_REQUIRED");
    }

    @Test
    void treatsAnyEducationAndExperienceAsUnconstrained() {
        PublicJobQueryService queryService =
                mock(PublicJobQueryService.class);
        when(queryService.matchingCandidates(any())).thenReturn(List.of(
                javaJob()
        ));
        NanaJobSearchTool tool = new NanaJobSearchTool(
                queryService,
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                principal(),
                new NanaToolCall(
                        "job_search",
                        """
                        {
                          "keywords":"Java 后端开发工程师",
                          "education":"ANY",
                          "experience":"ANY",
                          "size":5
                        }
                        """,
                        "trace-node-any"
                )
        );

        assertThat(result.status()).isEqualTo("SUCCESS");
        NanaJobSearchTool.JobSearchData data =
                (NanaJobSearchTool.JobSearchData) result.data();
        assertThat(data.items())
                .extracting(NanaJobSearchTool.MatchedJob::jobId)
                .containsExactly(31003L);
        assertThat(data.filters())
                .doesNotContainKeys("education", "experience");

        ArgumentCaptor<PublicJobQuery> query =
                ArgumentCaptor.forClass(PublicJobQuery.class);
        verify(queryService, org.mockito.Mockito.atLeastOnce())
                .matchingCandidates(query.capture());
        assertThat(query.getAllValues()).allSatisfy(value -> {
            assertThat(value.education()).isNull();
            assertThat(value.experience()).isNull();
        });
    }

    @Test
    void rejectsUnknownScopeArgumentsWithoutQueryingRecruitmentData() {
        PublicJobQueryService queryService =
                mock(PublicJobQueryService.class);
        NanaJobSearchTool tool = new NanaJobSearchTool(
                queryService,
                new ObjectMapper()
        );

        NanaToolResult result = tool.execute(
                principal(),
                new NanaToolCall(
                        "job_search",
                        """
                        {"city":"杭州","lifecycleStatus":"DRAFT"}
                        """,
                        "trace-node-2"
                )
        );

        assertThat(result.status()).isEqualTo("ERROR");
        assertThat(result.errorCode())
                .isEqualTo("NANA_TOOL_ARGUMENT_INVALID");
        verifyNoInteractions(queryService);
    }

    private AuthenticatedPrincipal principal() {
        return new AuthenticatedPrincipal(
                991L,
                PrincipalType.USER,
                "demo",
                List.of("USER")
        );
    }

    private PublicJobDetailView javaJob() {
        return job(
                31003L,
                "Java 后端工程师",
                List.of("Java", "Spring Boot"),
                "掌握 Java 与 Spring Boot",
                "负责平台后端服务开发"
        );
    }

    private PublicJobDetailView pythonRequirementsJob() {
        return job(
                31221L,
                "运维开发工程师",
                List.of("DevOps", "Linux"),
                "熟悉 Linux、Python 或 Go",
                "建设自动化运维和发布平台"
        );
    }

    private PublicJobDetailView unrelatedJob() {
        return job(
                31224L,
                "交互设计师",
                List.of("交互设计"),
                "熟悉原型和用户研究",
                "负责旅行产品交互设计"
        );
    }

    private PublicJobDetailView offDirectionJavaJob() {
        return job(
                31225L,
                "Java 培训讲师",
                List.of("Java", "技术培训"),
                "熟练掌握 Java，具备课程设计经验",
                "负责面向学员的 Java 技术课程和教学"
        );
    }

    private PublicJobDetailView job(
            long jobId,
            String title,
            List<String> tags,
            String requirements,
            String description
    ) {
        return new PublicJobDetailView(
                jobId,
                21002L,
                "演示企业",
                null,
                title,
                EmploymentType.FULL_TIME,
                "杭州",
                "杭州市",
                15000,
                25000,
                null,
                ExperienceLevel.FRESH_GRADUATE,
                EducationLevel.BACHELOR,
                "计算机相关专业",
                tags,
                description,
                requirements,
                "负责功能开发和持续改进",
                false,
                Instant.now().minusSeconds(jobId % 10 * 86_400),
                Instant.now().plusSeconds(30 * 86_400)
        );
    }
}
