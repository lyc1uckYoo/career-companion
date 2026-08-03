package com.careercompanion.recruitment.applicationplan.application;

import com.careercompanion.recruitment.applicationplan.persistence.ApplicationPlanMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicationPlanServiceTest {
    private final ApplicationPlanMapper mapper = mock(ApplicationPlanMapper.class);
    private final ApplicationPlanService service = new ApplicationPlanService(mapper);

    @Test
    void createsExternalPlanAndNormalizesFields() {
        when(mapper.findOwned(7, 41)).thenReturn(detail(41, null, "PLANNED", 0));
        org.mockito.Mockito.doAnswer(invocation -> {
            ApplicationPlanMapper.NewPlan plan = invocation.getArgument(0);
            plan.id = 41L;
            assertThat(plan.companyName).isEqualTo("Example");
            assertThat(plan.positionTitle).isEqualTo("Backend Engineer");
            assertThat(plan.status).isEqualTo("PLANNED");
            return null;
        }).when(mapper).insert(any());

        assertThat(service.create(7, null, null, " Example ",
                " Backend Engineer ", null, null, null).id()).isEqualTo(41);
    }

    @Test
    void linkedJobUsesServerSideSnapshotAndChecksResumeOwnership() {
        when(mapper.findVisibleJob(31)).thenReturn(
                new ApplicationPlanMapper.LinkedJob(31, 21, "Acme", "Java Engineer"));
        when(mapper.ownsResume(7, 11)).thenReturn(true);
        when(mapper.findOwned(7, 42)).thenReturn(detail(42, 31L, "SUBMITTED", 0));
        org.mockito.Mockito.doAnswer(invocation -> {
            ApplicationPlanMapper.NewPlan plan = invocation.getArgument(0);
            plan.id = 42L;
            assertThat(plan.companyId).isEqualTo(21);
            assertThat(plan.companyName).isEqualTo("Acme");
            assertThat(plan.positionTitle).isEqualTo("Java Engineer");
            return null;
        }).when(mapper).insert(any());

        service.create(7, 31L, 11L, "ignored", "ignored",
                "SUBMITTED", "sent by email", null);

        verify(mapper).ownsResume(7, 11);
    }

    @Test
    void statusUpdateUsesOwnershipAndOptimisticLock() {
        when(mapper.findOwned(7, 41)).thenReturn(detail(41, null, "PLANNED", 0));
        when(mapper.updateStatus(7, 41, "SUBMITTED", 0)).thenReturn(0);

        assertThatThrownBy(() -> service.updateStatus(7, 41, "submitted", 0))
                .isInstanceOf(ApplicationPlanException.class)
                .extracting("code")
                .isEqualTo("APPLICATION_PLAN_VERSION_CONFLICT");
    }

    @Test
    void deleteRequiresOwnerAndMatchingVersion() {
        when(mapper.findOwned(7, 41)).thenReturn(detail(41, null, "PLANNED", 2));
        when(mapper.delete(7, 41, 2)).thenReturn(1);

        service.delete(7, 41, 2);

        verify(mapper).delete(7, 41, 2);
    }

    @Test
    void listValidatesFiltersAndPaging() {
        when(mapper.list(7, "PLANNED", "java", 20, 0)).thenReturn(List.of());
        when(mapper.count(7, "PLANNED", "java")).thenReturn(0L);

        assertThat(service.list(7, 1, 20, "planned", " java ").items()).isEmpty();
        assertThatThrownBy(() -> service.list(7, 0, 20, null, null))
                .isInstanceOf(ApplicationPlanException.class);
        assertThatThrownBy(() -> service.list(7, 1, 20, "INTERVIEW", null))
                .isInstanceOf(ApplicationPlanException.class);
    }

    private ApplicationPlanViews.Detail detail(long id, Long jobId,
                                               String status, int version) {
        Instant now = Instant.parse("2026-07-29T08:00:00Z");
        return new ApplicationPlanViews.Detail(
                id, jobId == null ? null : 21L, jobId, null,
                "Example", "Backend Engineer", status, null,
                null, version, now, now);
    }
}
