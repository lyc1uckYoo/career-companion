package com.careercompanion.recruitment.job.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import static com.careercompanion.recruitment.job.domain.EducationLevel.BACHELOR;
import static com.careercompanion.recruitment.job.domain.EmploymentType.FULL_TIME;
import static com.careercompanion.recruitment.job.domain.ExperienceLevel.FRESH_GRADUATE;
import static com.careercompanion.recruitment.job.domain.JobViolation.CONTENT_INCOMPLETE;
import static com.careercompanion.recruitment.job.domain.JobViolation.CONTENT_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.TAG_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.TAG_LIMIT_EXCEEDED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobContentTest {

    @Test
    void normalizesTextAndDeduplicatesTagsInStableOrder() {
        JobContent content = completeContent(List.of(
                "  Ｊａｖａ  ",
                "java",
                " Spring   Boot "
        ));

        assertThat(content.title()).isEqualTo("Java后端工程师");
        assertThat(content.city()).isEqualTo("杭州");
        assertThat(content.tags()).containsExactly(
                new JobTag("java", "Java", 0),
                new JobTag("spring boot", "Spring Boot", 1)
        );
        assertThatCode(content::requireComplete).doesNotThrowAnyException();
    }

    @Test
    void allowsTitleOnlyDraftButRejectsIncompleteSubmission() {
        JobContent draft = JobContent.create(
                "  平台工程师  ",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                List.of()
        );

        assertThat(draft.title()).isEqualTo("平台工程师");
        assertViolation(draft::requireComplete, CONTENT_INCOMPLETE);
    }

    @Test
    void acceptsSalaryDescriptionWhenStructuredRangeIsAbsent() {
        JobContent content = JobContent.create(
                "产品工程师",
                FULL_TIME,
                "上海",
                null,
                null,
                null,
                "面议",
                FRESH_GRADUATE,
                BACHELOR,
                null,
                "负责招聘产品的服务端能力建设。",
                "具备良好的工程基础和协作意识。",
                null,
                false,
                null,
                List.of("Java")
        );

        assertThatCode(content::requireComplete).doesNotThrowAnyException();
    }

    @Test
    void requiresSalaryRangeOrDescriptionForCompleteSubmission() {
        JobContent content = JobContent.create(
                "产品工程师",
                FULL_TIME,
                "上海",
                null,
                null,
                null,
                null,
                FRESH_GRADUATE,
                BACHELOR,
                null,
                "负责招聘产品的服务端能力建设。",
                "具备良好的工程基础和协作意识。",
                null,
                false,
                null,
                List.of("Java")
        );

        assertViolation(content::requireComplete, CONTENT_INCOMPLETE);
    }

    @Test
    void rejectsInvalidSalaryAndFieldLengths() {
        assertViolation(
                () -> JobContent.create(
                        "Java后端工程师",
                        FULL_TIME,
                        "杭州",
                        null,
                        20_000,
                        10_000,
                        null,
                        FRESH_GRADUATE,
                        BACHELOR,
                        null,
                        "负责招聘平台后端服务开发与维护。",
                        "熟悉Java和Spring Boot开发。",
                        null,
                        false,
                        null,
                        List.of("Java")
                ),
                CONTENT_INVALID
        );

        assertViolation(
                () -> JobContent.create(
                        "A",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        false,
                        null,
                        List.of()
                ),
                CONTENT_INVALID
        );

        assertViolation(
                () -> JobContent.create(
                        "Java后端工程师",
                        FULL_TIME,
                        "杭州",
                        null,
                        15_000,
                        25_000,
                        null,
                        FRESH_GRADUATE,
                        BACHELOR,
                        null,
                        "正文过短",
                        "熟悉Java和Spring Boot开发。",
                        null,
                        false,
                        null,
                        List.of("Java")
                ),
                CONTENT_INVALID
        );
    }

    @Test
    void rejectsInvalidAndExcessiveTags() {
        assertViolation(() -> JobTag.normalizeAll(List.of(" ")), TAG_INVALID);
        assertViolation(
                () -> JobTag.normalizeAll(List.of("x".repeat(65))),
                TAG_INVALID
        );

        List<String> eleven = IntStream.range(0, 11)
                .mapToObj(index -> "tag-" + index)
                .toList();
        assertViolation(() -> JobTag.normalizeAll(eleven), TAG_LIMIT_EXCEEDED);
    }

    private static JobContent completeContent(List<String> tags) {
        return JobContent.create(
                "  Java后端工程师  ",
                FULL_TIME,
                " 杭州 ",
                " 未来科技城 ",
                15_000,
                25_000,
                null,
                FRESH_GRADUATE,
                BACHELOR,
                " 计算机相关专业 ",
                "负责招聘平台后端服务开发与领域能力建设。",
                "熟悉Java、Spring Boot和关系型数据库。",
                "参与接口设计、自动化测试和本地交付。",
                true,
                Instant.parse("2030-02-01T00:00:00Z"),
                tags
        );
    }

    private static void assertViolation(Runnable action, JobViolation expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(JobRuleException.class)
                .extracting(error -> ((JobRuleException) error).violation())
                .isEqualTo(expected);
    }
}
