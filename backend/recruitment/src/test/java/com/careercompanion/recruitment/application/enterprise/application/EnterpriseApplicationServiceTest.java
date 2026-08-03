package com.careercompanion.recruitment.application.enterprise.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.application.application.ApplicationActionCoordinator;
import com.careercompanion.recruitment.application.domain.ApplicationAction;
import com.careercompanion.recruitment.application.domain.ApplicationActorType;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.ContextRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.ApplicationStatsRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.EventRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.EventWrite;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.RootRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.SnapshotRow;
import com.careercompanion.recruitment.application.enterprise.persistence.EnterpriseApplicationMapper.SummaryRow;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EnterpriseApplicationServiceTest {

    private static final Instant SUBMITTED_AT =
            Instant.parse("2026-07-28T00:00:00Z");
    private static final Instant NOW =
            Instant.parse("2026-07-28T01:00:00Z");
    private static final long ENTERPRISE_ID = 2801L;
    private static final long COMPANY_ID = 2901L;
    private static final long APPLICATION_ID = 4901L;
    private static final String TRACE_ID = "task-0025-unit-trace";

    @Test
    void returnsOwnedApplicationStatsUsingShanghaiDayBoundary() {
        EnterpriseApplicationMapper mapper =
                mock(EnterpriseApplicationMapper.class);
        EnterpriseApplicationService service = service(mapper);
        Instant todayStart = Instant.parse("2026-07-27T16:00:00Z");
        Instant tomorrowStart = Instant.parse("2026-07-28T16:00:00Z");
        when(mapper.findContext(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.stats(COMPANY_ID, todayStart, tomorrowStart))
                .thenReturn(new ApplicationStatsRow(3, 2, 4, 1));

        EnterpriseApplicationViews.Stats result =
                service.stats(ENTERPRISE_ID);

        assertThat(result).isEqualTo(
                new EnterpriseApplicationViews.Stats(3, 2, 4, 1)
        );
        verify(mapper).stats(COMPANY_ID, todayStart, tomorrowStart);
    }

    @Test
    void listsOnlyQualifiedCompanyScopeWithSnapshotSummary() {
        EnterpriseApplicationMapper mapper =
                mock(EnterpriseApplicationMapper.class);
        EnterpriseApplicationService service = service(mapper);
        EnterpriseApplicationQuery query = EnterpriseApplicationQuery.parse(
                "1",
                "20",
                "submitted",
                "3901",
                "candidate"
        );
        when(mapper.findContext(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.count(COMPANY_ID, query)).thenReturn(1L);
        when(mapper.findPage(COMPANY_ID, query)).thenReturn(List.of(
                new SummaryRow(
                        APPLICATION_ID,
                        3901L,
                        "Java Backend Engineer",
                        COMPANY_ID,
                        "Approved Company",
                        ApplicationStatus.SUBMITTED,
                        0,
                        "Candidate Alpha",
                        "alpha@example.test",
                        "Backend Engineer",
                        100,
                        SUBMITTED_AT,
                        SUBMITTED_AT,
                        null
                )
        ));

        EnterpriseApplicationViews.Page result = service.list(
                ENTERPRISE_ID,
                query
        );

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.items()).singleElement().satisfies(item -> {
            assertThat(item.applicantName()).isEqualTo("Candidate Alpha");
            assertThat(item.email()).isEqualTo("alpha@example.test");
            assertThat(item.targetPosition()).isEqualTo("Backend Engineer");
            assertThat(item.completeness()).isEqualTo(100);
        });
        verify(mapper).count(COMPANY_ID, query);
        verify(mapper).findPage(COMPANY_ID, query);
    }

    @Test
    void returnsEmptyPageWithoutRunningPageQueryPastTotal() {
        EnterpriseApplicationMapper mapper =
                mock(EnterpriseApplicationMapper.class);
        EnterpriseApplicationService service = service(mapper);
        EnterpriseApplicationQuery query = EnterpriseApplicationQuery.parse(
                "3",
                "20",
                null,
                null,
                null
        );
        when(mapper.findContext(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.count(COMPANY_ID, query)).thenReturn(1L);

        EnterpriseApplicationViews.Page result = service.list(
                ENTERPRISE_ID,
                query
        );

        assertThat(result.items()).isEmpty();
        assertThat(result.total()).isEqualTo(1);
        verify(mapper, never()).findPage(any(Long.class), any());
    }

    @Test
    void readsImmutableSnapshotAndRedactedTimeline() {
        EnterpriseApplicationMapper mapper =
                mock(EnterpriseApplicationMapper.class);
        EnterpriseApplicationService service = service(mapper);
        RootRow row = root(
                ApplicationStatus.SCREENING,
                1,
                NOW.minusSeconds(600),
                null
        );
        when(mapper.findContext(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.findOwned(COMPANY_ID, APPLICATION_ID)).thenReturn(row);
        when(mapper.findSnapshot(APPLICATION_ID)).thenReturn(snapshot());
        when(mapper.findTimeline(APPLICATION_ID)).thenReturn(List.of(
                new EventRow(
                        1,
                        ApplicationAction.SUBMIT,
                        null,
                        ApplicationStatus.SUBMITTED,
                        null,
                        0,
                        ApplicationActorType.USER,
                        null,
                        SUBMITTED_AT
                ),
                new EventRow(
                        2,
                        ApplicationAction.START_SCREENING,
                        ApplicationStatus.SUBMITTED,
                        ApplicationStatus.SCREENING,
                        0L,
                        1,
                        ApplicationActorType.ENTERPRISE,
                        null,
                        NOW.minusSeconds(600)
                )
        ));

        EnterpriseApplicationViews.Detail result = service.get(
                ENTERPRISE_ID,
                APPLICATION_ID
        );

        assertThat(result.resumeSnapshot().name())
                .isEqualTo("Candidate Alpha");
        assertThat(result.resumeSnapshot().education())
                .singleElement()
                .extracting(EnterpriseApplicationViews.Education::schoolName)
                .isEqualTo("Example University");
        assertThat(result.timeline()).extracting(
                EnterpriseApplicationViews.Event::actorType
        ).containsExactly(
                ApplicationActorType.USER,
                ApplicationActorType.ENTERPRISE
        );
    }

    @Test
    void derivesEachAllowedEnterpriseActionFromTargetStatus() {
        assertTransition(
                ApplicationStatus.SUBMITTED,
                0,
                ApplicationStatus.SCREENING,
                null,
                ApplicationAction.START_SCREENING
        );
        assertTransition(
                ApplicationStatus.SCREENING,
                1,
                ApplicationStatus.INTERVIEW,
                null,
                ApplicationAction.ENTER_INTERVIEW
        );
        assertTransition(
                ApplicationStatus.INTERVIEW,
                2,
                ApplicationStatus.OFFER,
                null,
                ApplicationAction.MAKE_OFFER
        );
        assertTransition(
                ApplicationStatus.SCREENING,
                1,
                ApplicationStatus.REJECTED,
                "  Experience does not match  ",
                ApplicationAction.REJECT
        );
    }

    @Test
    void rejectsInvalidTargetReasonStateAndVersionWithoutWriting() {
        EnterpriseApplicationMapper mapper =
                mock(EnterpriseApplicationMapper.class);
        EnterpriseApplicationService service = service(mapper);
        when(mapper.findContextForUpdate(ENTERPRISE_ID))
                .thenReturn(context());
        when(mapper.findOwnedForUpdate(COMPANY_ID, APPLICATION_ID))
                .thenReturn(root(
                        ApplicationStatus.SUBMITTED,
                        0,
                        SUBMITTED_AT,
                        null
                ));

        assertApiCode(
                () -> service.transition(
                        ENTERPRISE_ID,
                        APPLICATION_ID,
                        ApplicationStatus.SCREENING,
                        0,
                        "not allowed",
                        TRACE_ID
                ),
                "APPLICATION_VALIDATION_FAILED"
        );
        assertApiCode(
                () -> service.transition(
                        ENTERPRISE_ID,
                        APPLICATION_ID,
                        ApplicationStatus.REJECTED,
                        0,
                        " ",
                        TRACE_ID
                ),
                "APPLICATION_REJECTION_REASON_REQUIRED"
        );
        assertApiCode(
                () -> service.transition(
                        ENTERPRISE_ID,
                        APPLICATION_ID,
                        ApplicationStatus.REJECTED,
                        0,
                        "x".repeat(501),
                        TRACE_ID
                ),
                "APPLICATION_REJECTION_REASON_REQUIRED"
        );
        assertApiCode(
                () -> service.transition(
                        ENTERPRISE_ID,
                        APPLICATION_ID,
                        ApplicationStatus.OFFER,
                        0,
                        null,
                        TRACE_ID
                ),
                "APPLICATION_STATE_CONFLICT"
        );
        assertApiCode(
                () -> service.transition(
                        ENTERPRISE_ID,
                        APPLICATION_ID,
                        ApplicationStatus.SCREENING,
                        99,
                        null,
                        TRACE_ID
                ),
                "APPLICATION_VERSION_CONFLICT"
        );
        assertApiCode(
                () -> service.transition(
                        ENTERPRISE_ID,
                        APPLICATION_ID,
                        ApplicationStatus.WITHDRAWN,
                        0,
                        null,
                        TRACE_ID
                ),
                "APPLICATION_VALIDATION_FAILED"
        );
        verify(mapper, never()).transition(any());
        verify(mapper, never()).insertEvent(any());
    }

    @Test
    void rejectsUnqualifiedContextAndForeignApplication() {
        EnterpriseApplicationMapper mapper =
                mock(EnterpriseApplicationMapper.class);
        EnterpriseApplicationService service = service(mapper);
        when(mapper.findContext(ENTERPRISE_ID)).thenReturn(new ContextRow(
                ENTERPRISE_ID,
                COMPANY_ID,
                EnterpriseAccountStatus.PENDING_REVIEW,
                COMPANY_ID,
                CompanyReviewStatus.APPROVED
        ));

        assertThatThrownBy(() -> service.get(
                ENTERPRISE_ID,
                APPLICATION_ID
        )).isInstanceOf(AuthorizationException.class);

        when(mapper.findContext(ENTERPRISE_ID)).thenReturn(context());
        when(mapper.findOwned(COMPANY_ID, APPLICATION_ID)).thenReturn(null);
        assertApiCode(
                () -> service.get(ENTERPRISE_ID, APPLICATION_ID),
                "APPLICATION_NOT_FOUND"
        );
    }

    private void assertTransition(
            ApplicationStatus beforeStatus,
            long beforeVersion,
            ApplicationStatus targetStatus,
            String reason,
            ApplicationAction expectedAction
    ) {
        EnterpriseApplicationMapper mapper =
                mock(EnterpriseApplicationMapper.class);
        EnterpriseApplicationService service = service(mapper);
        Instant updatedAt = NOW.minusSeconds(600);
        RootRow before = root(
                beforeStatus,
                beforeVersion,
                updatedAt,
                null
        );
        Instant terminalAt = targetStatus == ApplicationStatus.REJECTED
                ? NOW
                : null;
        RootRow after = root(
                targetStatus,
                beforeVersion + 1,
                NOW,
                terminalAt
        );
        when(mapper.findContextForUpdate(ENTERPRISE_ID))
                .thenReturn(context());
        when(mapper.findOwnedForUpdate(COMPANY_ID, APPLICATION_ID))
                .thenReturn(before);
        when(mapper.transition(any())).thenReturn(1);
        when(mapper.insertEvent(any())).thenReturn(1);
        when(mapper.findEventId(
                APPLICATION_ID,
                beforeVersion + 1
        )).thenReturn(99L);
        when(mapper.findOwned(COMPANY_ID, APPLICATION_ID)).thenReturn(after);
        when(mapper.findSnapshot(APPLICATION_ID)).thenReturn(snapshot());
        when(mapper.findTimeline(APPLICATION_ID)).thenReturn(List.of());

        EnterpriseApplicationViews.Detail result = service.transition(
                ENTERPRISE_ID,
                APPLICATION_ID,
                targetStatus,
                beforeVersion,
                reason,
                TRACE_ID
        );

        assertThat(result.status()).isEqualTo(targetStatus);
        assertThat(result.version()).isEqualTo(beforeVersion + 1);
        ArgumentCaptor<EventWrite> event = ArgumentCaptor.forClass(
                EventWrite.class
        );
        verify(mapper).insertEvent(event.capture());
        assertThat(event.getValue().action()).isEqualTo(expectedAction);
        assertThat(event.getValue().actorType())
                .isEqualTo(ApplicationActorType.ENTERPRISE);
        assertThat(event.getValue().principalId()).isEqualTo(ENTERPRISE_ID);
        if (expectedAction == ApplicationAction.REJECT) {
            assertThat(event.getValue().reason())
                    .isEqualTo("Experience does not match");
        } else {
            assertThat(event.getValue().reason()).isNull();
        }
    }

    private EnterpriseApplicationService service(
            EnterpriseApplicationMapper mapper
    ) {
        return new EnterpriseApplicationService(
                mapper,
                Clock.fixed(NOW, ZoneOffset.UTC),
                new EnterpriseApplicationSnapshotReader(),
                mock(ApplicationActionCoordinator.class)
        );
    }

    private ContextRow context() {
        return new ContextRow(
                ENTERPRISE_ID,
                COMPANY_ID,
                EnterpriseAccountStatus.ACTIVE,
                COMPANY_ID,
                CompanyReviewStatus.APPROVED
        );
    }

    private RootRow root(
            ApplicationStatus status,
            long version,
            Instant updatedAt,
            Instant terminalAt
    ) {
        return new RootRow(
                APPLICATION_ID,
                1801L,
                COMPANY_ID,
                3901L,
                "Java Backend Engineer",
                "Approved Company",
                status,
                version,
                SUBMITTED_AT,
                updatedAt,
                terminalAt
        );
    }

    private SnapshotRow snapshot() {
        return new SnapshotRow(
                APPLICATION_ID,
                1,
                """
                {
                  "title":"Backend Resume",
                  "description":null,
                  "templateCode":"BASIC_01",
                  "name":"Candidate Alpha",
                  "phone":"+8613800001801",
                  "email":"alpha@example.test",
                  "targetPosition":"Backend Engineer",
                  "avatarUrl":null,
                  "completeness":100,
                  "education":[{
                    "id":1,
                    "schoolName":"Example University",
                    "majorName":"Software Engineering",
                    "degree":"Bachelor",
                    "startMonth":"2022-09",
                    "endMonth":"2026-06",
                    "current":false,
                    "description":null,
                    "sortOrder":0
                  }],
                  "experiences":[],
                  "skills":[{"id":1,"name":"Java","sortOrder":0}]
                }
                """,
                "a".repeat(64),
                SUBMITTED_AT
        );
    }

    private void assertApiCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting(throwable -> ((ApiException) throwable).code())
                .isEqualTo(code);
    }
}
