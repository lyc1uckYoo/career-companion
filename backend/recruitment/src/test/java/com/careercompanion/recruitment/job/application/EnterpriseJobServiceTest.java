package com.careercompanion.recruitment.job.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.job.domain.EducationLevel;
import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.ExperienceLevel;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobContextRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobEventWriteRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobInsertRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobMapper;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobMapper.JobStatsRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobTagRow;
import com.careercompanion.recruitment.job.persistence.EnterpriseJobWriteRow;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EnterpriseJobServiceTest {

    private static final long ENTERPRISE_ID = 29001L;
    private static final long COMPANY_ID = 29101L;
    private static final long JOB_ID = 29201L;
    private static final String TRACE_ID = "task-0019-unit-trace";
    private static final Instant NOW = Instant.parse("2026-07-27T12:00:00Z");
    private static final Instant FUTURE = Instant.parse("2026-08-27T12:00:00Z");

    private final EnterpriseJobMapper mapper = mock(EnterpriseJobMapper.class);
    private final EnterpriseJobService service = new EnterpriseJobService(
            mapper,
            Clock.fixed(NOW, ZoneOffset.UTC)
    );

    @Test
    void returnsOwnedJobStatusStats() {
        when(mapper.findContext(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.stats(COMPANY_ID))
                .thenReturn(new JobStatsRow(12, 4, 3, 2, 2, 1));

        EnterpriseJobStatsView result = service.stats(ENTERPRISE_ID);

        assertThat(result).isEqualTo(
                new EnterpriseJobStatsView(12, 4, 3, 2, 2, 1)
        );
        verify(mapper).stats(COMPANY_ID);
    }

    @Test
    void listsAndReadsOnlyTheServerDerivedCompany() {
        when(mapper.findContext(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.listOwnedJobs(COMPANY_ID, query()))
                .thenReturn(List.of(row(JobLifecycleStatus.DRAFT, 0, 0, "职位草稿")));
        when(mapper.countOwnedJobs(COMPANY_ID, query())).thenReturn(1L);
        when(mapper.findOwnedJob(COMPANY_ID, JOB_ID))
                .thenReturn(row(JobLifecycleStatus.DRAFT, 0, 0, "职位草稿"));
        when(mapper.findTags(JOB_ID)).thenReturn(List.of());
        when(mapper.findRecentEvents(JOB_ID)).thenReturn(List.of());

        EnterpriseJobPageView page = service.list(ENTERPRISE_ID, query());
        EnterpriseJobDetailView detail = service.get(ENTERPRISE_ID, JOB_ID);

        assertThat(page.total()).isOne();
        assertThat(page.items()).extracting(EnterpriseJobSummaryView::jobId)
                .containsExactly(JOB_ID);
        assertThat(detail.companyId()).isEqualTo(COMPANY_ID);
        verify(mapper).findOwnedJob(COMPANY_ID, JOB_ID);

        when(mapper.findOwnedJob(COMPANY_ID, 99999L)).thenReturn(null);
        assertCode(
                () -> service.get(ENTERPRISE_ID, 99999L),
                "JOB_NOT_FOUND"
        );
    }

    @Test
    void createsDraftWithNormalizedTagsAndCreateEvent() {
        when(mapper.findContextForUpdate(ENTERPRISE_ID)).thenReturn(context());
        doAnswer(invocation -> {
            EnterpriseJobInsertRow insert = invocation.getArgument(0);
            insert.setId(JOB_ID);
            return 1;
        }).when(mapper).insertJob(any(EnterpriseJobInsertRow.class));
        when(mapper.insertTags(anyLong(), any())).thenReturn(2);
        when(mapper.insertEvent(any())).thenReturn(1);
        when(mapper.findOwnedJob(COMPANY_ID, JOB_ID))
                .thenReturn(row(JobLifecycleStatus.DRAFT, 0, 0, "规范化职位"));
        when(mapper.findTags(JOB_ID)).thenReturn(List.of(
                new EnterpriseJobTagRow("java", "Java", 0),
                new EnterpriseJobTagRow("mysql", "MySQL", 1)
        ));
        when(mapper.findRecentEvents(JOB_ID)).thenReturn(List.of());

        EnterpriseJobDetailView created = service.create(
                ENTERPRISE_ID,
                command("  规范化职位  ", List.of(" Java ", "java", "MySQL")),
                TRACE_ID
        );

        assertThat(created.status()).isEqualTo(JobLifecycleStatus.DRAFT);
        assertThat(created.tags()).containsExactly("Java", "MySQL");
        ArgumentCaptor<EnterpriseJobEventWriteRow> event =
                ArgumentCaptor.forClass(EnterpriseJobEventWriteRow.class);
        verify(mapper).insertEvent(event.capture());
        assertThat(event.getValue().eventType().name()).isEqualTo("CREATE");
        assertThat(event.getValue().jobVersionBefore()).isNull();
        assertThat(event.getValue().jobVersionAfter()).isZero();
        assertThat(event.getValue().traceId()).isEqualTo(TRACE_ID);
    }

    @Test
    void normalizedNoOpDoesNotWriteJobTagsOrEvent() {
        EnterpriseJobRow current =
                row(JobLifecycleStatus.DRAFT, 0, 0, "规范化职位");
        when(mapper.findContextForUpdate(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.findOwnedJobForUpdate(COMPANY_ID, JOB_ID))
                .thenReturn(current);
        when(mapper.findTags(JOB_ID)).thenReturn(List.of(
                new EnterpriseJobTagRow("java", "Java", 0),
                new EnterpriseJobTagRow("mysql", "MySQL", 1)
        ));
        when(mapper.findRecentEvents(JOB_ID)).thenReturn(List.of());

        EnterpriseJobDetailView result = service.update(
                ENTERPRISE_ID,
                JOB_ID,
                0,
                command(
                        "  规范化职位  ",
                        List.of(" Java ", "java", "MySQL")
                ),
                TRACE_ID
        );

        assertThat(result.version()).isZero();
        verify(mapper, never()).updateJob(any(EnterpriseJobWriteRow.class));
        verify(mapper, never()).deleteTags(anyLong());
        verify(mapper, never()).insertEvent(any());
    }

    @Test
    void actualUpdateReplacesTagsAndWritesOneVersionedEvent() {
        EnterpriseJobRow current =
                row(JobLifecycleStatus.DRAFT, 2, 1, "旧职位标题");
        EnterpriseJobRow updated =
                row(JobLifecycleStatus.DRAFT, 3, 2, "新职位标题");
        when(mapper.findContextForUpdate(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.findOwnedJobForUpdate(COMPANY_ID, JOB_ID))
                .thenReturn(current);
        when(mapper.findTags(JOB_ID))
                .thenReturn(
                        List.of(new EnterpriseJobTagRow("java", "Java", 0)),
                        List.of(new EnterpriseJobTagRow("spring", "Spring", 0))
                );
        when(mapper.updateJob(any())).thenReturn(1);
        when(mapper.insertTags(anyLong(), any())).thenReturn(1);
        when(mapper.insertEvent(any())).thenReturn(1);
        when(mapper.findOwnedJob(COMPANY_ID, JOB_ID)).thenReturn(updated);
        when(mapper.findRecentEvents(JOB_ID)).thenReturn(List.of());

        EnterpriseJobDetailView result = service.update(
                ENTERPRISE_ID,
                JOB_ID,
                2,
                command("新职位标题", List.of("Spring")),
                TRACE_ID
        );

        assertThat(result.version()).isEqualTo(3);
        assertThat(result.contentVersion()).isEqualTo(2);
        ArgumentCaptor<EnterpriseJobWriteRow> write =
                ArgumentCaptor.forClass(EnterpriseJobWriteRow.class);
        verify(mapper).updateJob(write.capture());
        assertThat(write.getValue().expectedVersion()).isEqualTo(2);
        assertThat(write.getValue().state().version()).isEqualTo(3);
        assertThat(write.getValue().state().contentVersion()).isEqualTo(2);
        verify(mapper).deleteTags(JOB_ID);
        verify(mapper).insertEvent(any());
    }

    @Test
    void mapsVersionStateExpirationAndQualificationViolations() {
        when(mapper.findContextForUpdate(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.findOwnedJobForUpdate(COMPANY_ID, JOB_ID))
                .thenReturn(row(JobLifecycleStatus.DRAFT, 1, 0, "职位草稿"));
        when(mapper.findTags(JOB_ID)).thenReturn(List.of());

        assertCode(
                () -> service.submit(
                        ENTERPRISE_ID,
                        JOB_ID,
                        0,
                        TRACE_ID
                ),
                "JOB_VERSION_CONFLICT"
        );

        when(mapper.findOwnedJobForUpdate(COMPANY_ID, JOB_ID))
                .thenReturn(row(JobLifecycleStatus.DRAFT, 1, 0, "职位草稿"));
        assertCode(
                () -> service.offline(
                        ENTERPRISE_ID,
                        JOB_ID,
                        1,
                        null,
                        TRACE_ID
                ),
                "JOB_STATE_CONFLICT"
        );

        when(mapper.findContextForUpdate(ENTERPRISE_ID)).thenReturn(
                new EnterpriseJobContextRow(
                ENTERPRISE_ID,
                COMPANY_ID,
                EnterpriseAccountStatus.ACTIVE,
                COMPANY_ID,
                CompanyReviewStatus.REJECTED
        ));
        assertCode(
                () -> service.create(
                        ENTERPRISE_ID,
                        command("职位草稿", List.of()),
                        TRACE_ID
                ),
                "JOB_COMPANY_NOT_APPROVED"
        );
    }

    @Test
    void softDeletesOnlyOwnedDraftWithMatchingVersion() {
        when(mapper.findContextForUpdate(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.findOwnedJobForUpdate(COMPANY_ID, JOB_ID))
                .thenReturn(row(JobLifecycleStatus.DRAFT, 2, 1, "draft"));
        when(mapper.archiveDraft(
                COMPANY_ID, JOB_ID, 2, ENTERPRISE_ID, NOW)).thenReturn(1);

        service.deleteDraft(
                ENTERPRISE_ID, JOB_ID, 2, TRACE_ID);

        verify(mapper).archiveDraft(
                COMPANY_ID, JOB_ID, 2, ENTERPRISE_ID, NOW);
    }

    @Test
    void rejectsDeletingPublishedJob() {
        when(mapper.findContextForUpdate(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.findOwnedJobForUpdate(COMPANY_ID, JOB_ID))
                .thenReturn(row(JobLifecycleStatus.PUBLISHED, 2, 1, "published"));

        assertCode(
                () -> service.deleteDraft(
                        ENTERPRISE_ID, JOB_ID, 2, TRACE_ID),
                "JOB_STATE_CONFLICT"
        );
        verify(mapper, never()).archiveDraft(
                anyLong(), anyLong(), anyLong(), anyLong(), any());
    }

    private EnterpriseJobQuery query() {
        return EnterpriseJobQuery.parse(
                "1",
                "20",
                null,
                null,
                null,
                null
        );
    }

    private EnterpriseJobContentCommand command(
            String title,
            List<String> tags
    ) {
        return new EnterpriseJobContentCommand(
                title,
                EmploymentType.FULL_TIME,
                "上海",
                null,
                15000,
                25000,
                null,
                ExperienceLevel.ONE_TO_THREE_YEARS,
                EducationLevel.BACHELOR,
                null,
                "负责统一招聘系统后端功能开发。",
                "熟悉 Java、Spring Boot 和 MySQL。",
                null,
                false,
                FUTURE,
                tags
        );
    }

    private EnterpriseJobContextRow context() {
        return new EnterpriseJobContextRow(
                ENTERPRISE_ID,
                COMPANY_ID,
                EnterpriseAccountStatus.ACTIVE,
                COMPANY_ID,
                CompanyReviewStatus.APPROVED
        );
    }

    private EnterpriseJobRow row(
            JobLifecycleStatus status,
            long version,
            long contentVersion,
            String title
    ) {
        Long submittedVersion = switch (status) {
            case PENDING_REVIEW, REJECTED -> contentVersion;
            default -> null;
        };
        Long approvedVersion = switch (status) {
            case PUBLISHED, OFFLINE -> contentVersion;
            default -> null;
        };
        return new EnterpriseJobRow(
                JOB_ID,
                COMPANY_ID,
                title,
                EmploymentType.FULL_TIME,
                "上海",
                null,
                15000,
                25000,
                null,
                ExperienceLevel.ONE_TO_THREE_YEARS,
                EducationLevel.BACHELOR,
                null,
                "负责统一招聘系统后端功能开发。",
                "熟悉 Java、Spring Boot 和 MySQL。",
                null,
                false,
                status,
                version,
                contentVersion,
                submittedVersion,
                approvedVersion,
                submittedVersion == null ? null : NOW.minusSeconds(86_400),
                approvedVersion == null ? null : NOW.minusSeconds(86_400),
                status == JobLifecycleStatus.OFFLINE ? NOW : null,
                FUTURE,
                null,
                null,
                NOW.minusSeconds(172_800),
                NOW
        );
    }

    private static void assertCode(Runnable action, String expectedCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.code()).isEqualTo(expectedCode));
    }
}
