package com.careercompanion.recruitment.job.publicview.application;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;
import com.careercompanion.recruitment.job.publicview.persistence.PublicJobMapper;
import com.careercompanion.recruitment.job.publicview.persistence.PublicJobRow;
import com.careercompanion.recruitment.job.publicview.persistence.PublicJobTagRow;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicJobQueryServiceTest {

    private static final long JOB_ID = 31003L;
    private static final Instant NOW = Instant.parse("2026-07-27T12:00:00Z");
    private static final Instant FUTURE =
            Instant.parse("2026-07-28T12:00:00Z");

    private final PublicJobMapper mapper = mock(PublicJobMapper.class);
    private final PublicJobQueryService service = new PublicJobQueryService(
            mapper,
            Clock.fixed(NOW, ZoneOffset.UTC)
    );

    @Test
    void parsesAndNormalizesAllPublicFilters() {
        PublicJobQuery query = PublicJobQuery.parse(
                "2",
                "10",
                "100%_=",
                List.of(" 杭州 ", "杭州"),
                List.of(" Java ", "JAVA", "Spring Boot"),
                "15000",
                "30000",
                "bachelor",
                " 演示% ",
                List.of("full_time", "FULL_TIME", "internship"),
                "fresh_graduate",
                "salary_desc"
        );

        assertThat(query.offset()).isEqualTo(10);
        assertThat(query.keywords()).isEqualTo("100=%=_==");
        assertThat(query.cities()).containsExactly("杭州");
        assertThat(query.skills()).containsExactly("java", "spring boot");
        assertThat(query.employmentTypes()).containsExactly(
                EmploymentType.FULL_TIME,
                EmploymentType.INTERNSHIP
        );
        assertThat(query.education()).isEqualTo(EducationLevel.BACHELOR);
        assertThat(query.experience())
                .isEqualTo(ExperienceLevel.FRESH_GRADUATE);
        assertThat(query.company()).isEqualTo("演示=%");
        assertThat(query.salarySort()).isTrue();

        assertThatThrownBy(() -> PublicJobQuery.parse(
                "1",
                "20",
                null,
                null,
                null,
                "30000",
                "15000",
                null,
                null,
                null,
                null,
                "NEWEST"
        )).isInstanceOf(PublicJobException.class)
                .extracting("code")
                .isEqualTo("JOB_VALIDATION_FAILED");
    }

    @Test
    void returnsVisiblePageWithBatchTagsAndUnicodeExcerpt() {
        PublicJobQuery query = defaultQuery();
        PublicJobRow row = visibleRow(
                "😀".repeat(170),
                CompanyReviewStatus.APPROVED,
                EnterpriseAccountStatus.ACTIVE,
                FUTURE
        );
        when(mapper.count(query, NOW)).thenReturn(1L);
        when(mapper.findPage(query, NOW)).thenReturn(List.of(row));
        when(mapper.findTagsByJobIds(List.of(JOB_ID))).thenReturn(tags());

        PublicJobPageView result = service.list(query);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.items()).singleElement().satisfies(item -> {
            assertThat(item.tags()).containsExactly("Java", "Spring Boot");
            assertThat(item.descriptionExcerpt().codePointCount(
                    0,
                    item.descriptionExcerpt().length()
            )).isEqualTo(160);
            assertThat(item.jobId()).isEqualTo(JOB_ID);
        });
    }

    @Test
    void returnsOnlyPublicFieldsInVisibleDetail() {
        PublicJobRow row = visibleRow(
                "负责服务端核心业务系统开发",
                CompanyReviewStatus.APPROVED,
                EnterpriseAccountStatus.ACTIVE,
                FUTURE
        );
        when(mapper.findVisibleById(JOB_ID, NOW)).thenReturn(row);
        when(mapper.findTagsByJobIds(List.of(JOB_ID))).thenReturn(tags());

        PublicJobDetailView result = service.get(JOB_ID);

        assertThat(result.jobId()).isEqualTo(JOB_ID);
        assertThat(result.companyName()).isEqualTo("演示科技");
        assertThat(result.tags()).containsExactly("Java", "Spring Boot");
        assertThat(result.publishedAt()).isEqualTo(NOW.minusSeconds(60));
    }

    @Test
    void hidesMissingJobAndRejectsMapperVisibilityDrift() {
        when(mapper.findVisibleById(999L, NOW)).thenReturn(null);
        assertThatThrownBy(() -> service.get(999L))
                .isInstanceOf(PublicJobException.class)
                .extracting("code")
                .isEqualTo("JOB_NOT_FOUND");

        PublicJobQuery query = defaultQuery();
        PublicJobRow expired = visibleRow(
                "负责服务端核心业务系统开发",
                CompanyReviewStatus.APPROVED,
                EnterpriseAccountStatus.ACTIVE,
                NOW
        );
        when(mapper.count(query, NOW)).thenReturn(1L);
        when(mapper.findPage(query, NOW)).thenReturn(List.of(expired));
        when(mapper.findTagsByJobIds(List.of(JOB_ID))).thenReturn(tags());

        assertThatThrownBy(() -> service.list(query))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("non-visible");
    }

    private PublicJobQuery defaultQuery() {
        return PublicJobQuery.parse(
                "1",
                "20",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "NEWEST"
        );
    }

    private PublicJobRow visibleRow(
            String description,
            CompanyReviewStatus companyStatus,
            EnterpriseAccountStatus accountStatus,
            Instant expiresAt
    ) {
        return new PublicJobRow(
                JOB_ID,
                21002L,
                "演示科技",
                "/api/files/company-logo.png",
                companyStatus,
                accountStatus,
                "Java 后端工程师",
                EmploymentType.FULL_TIME,
                "杭州",
                "滨江区",
                15000,
                25000,
                null,
                ExperienceLevel.ONE_TO_THREE_YEARS,
                EducationLevel.BACHELOR,
                "计算机相关专业",
                description,
                "熟悉 Java 与 Spring Boot 开发",
                "参与系统设计与代码评审",
                false,
                JobLifecycleStatus.PUBLISHED,
                2,
                1,
                1L,
                1L,
                NOW.minusSeconds(120),
                NOW.minusSeconds(60),
                null,
                expiresAt
        );
    }

    private List<PublicJobTagRow> tags() {
        return List.of(
                new PublicJobTagRow(JOB_ID, "java", "Java", 0),
                new PublicJobTagRow(
                        JOB_ID,
                        "spring boot",
                        "Spring Boot",
                        1
                )
        );
    }
}
