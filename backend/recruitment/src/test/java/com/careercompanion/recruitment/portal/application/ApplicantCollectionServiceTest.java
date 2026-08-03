package com.careercompanion.recruitment.portal.application;

import com.careercompanion.recruitment.job.publicview.application.PublicJobQueryService;
import com.careercompanion.recruitment.portal.persistence.ApplicantCollectionMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicantCollectionServiceTest {
    private final ApplicantCollectionMapper mapper = mock(ApplicantCollectionMapper.class);
    private final PublicJobQueryService jobService = mock(PublicJobQueryService.class);
    private final PublicPortalService portalService = mock(PublicPortalService.class);
    private final ApplicantCollectionService service =
            new ApplicantCollectionService(mapper, jobService, portalService);

    @Test
    void collectionIsIdempotentAndRequiresPublicTarget() {
        var active = new PublicPortalViews.RelationStatus(
                31, true, Instant.parse("2026-07-28T10:00:00Z"));
        when(mapper.visibleJob(31)).thenReturn(true);
        when(mapper.jobStatus(7, 31)).thenReturn(active);

        assertThat(service.setJob(7, 31, true)).isEqualTo(active);
        verify(mapper).collectJob(7, 31);

        when(mapper.visibleJob(99)).thenReturn(false);
        assertThatThrownBy(() -> service.setJob(7, 99, true))
                .isInstanceOf(PublicPortalException.class)
                .extracting("code")
                .isEqualTo("COLLECTION_TARGET_NOT_FOUND");
        verify(mapper, never()).collectJob(7, 99);
    }

    @Test
    void missingRelationCanBeRemovedRepeatedly() {
        when(mapper.unfollowCompany(7, 21)).thenReturn(0);

        var status = service.setCompany(7, 21, false);

        assertThat(status.targetId()).isEqualTo(21);
        assertThat(status.active()).isFalse();
        assertThat(status.updatedAt()).isNull();
    }

    @Test
    void validatesRecentWindowAndListPaging() {
        assertThatThrownBy(() -> service.recentCount(7, 0))
                .isInstanceOf(PublicPortalException.class);
        assertThatThrownBy(() -> service.jobs(
                7, 1, 101, null, null, null, null))
                .isInstanceOf(PublicPortalException.class);
        assertThatThrownBy(() -> service.companies(
                7, 0, 20, null, null, null))
                .isInstanceOf(PublicPortalException.class);
        assertThatThrownBy(() -> service.jobs(
                7, 1, 20, null, "not-a-type", null, null))
                .isInstanceOf(PublicPortalException.class);
    }
}
