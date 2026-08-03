package com.careercompanion.recruitment.application.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.application.domain.ApplicationAction;
import com.careercompanion.recruitment.application.domain.ApplicationActorType;
import com.careercompanion.recruitment.application.domain.ApplicationStatus;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.ApplicationInsert;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.EducationRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.EventRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.EventWrite;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.ExperienceRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.JobRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.ResumeRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.RootRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.SkillRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.SnapshotRow;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.SnapshotWrite;
import com.careercompanion.recruitment.application.persistence.ApplicantApplicationMapper.WithdrawWrite;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicantApplicationServiceTest {

    private static final long APPLICANT_ID = 1501L;
    private static final long APPLICATION_ID = 45001L;
    private static final long COMPANY_ID = 2501L;
    private static final long JOB_ID = 3501L;
    private static final long RESUME_ID = 5501L;
    private static final String KEY = "submit-unit-0001";
    private static final String TRACE_ID = "task-0024-unit-trace";
    private static final Instant NOW =
            Instant.parse("2026-07-28T01:00:00Z");

    private final ApplicantApplicationMapper mapper =
            mock(ApplicantApplicationMapper.class);
    private final ApplicationSnapshotFactory snapshots =
            new ApplicationSnapshotFactory();
    private final ApplicationActionCoordinator actions =
            mock(ApplicationActionCoordinator.class);
    private final ApplicantApplicationService service =
            new ApplicantApplicationService(
                    mapper,
                    Clock.fixed(NOW, ZoneOffset.UTC),
                    snapshots,
                    actions
            );

    @Test
    void submitsCanonicalSnapshotAndThreeFacts() {
        stubFirstSubmission();

        ApplicantApplicationViews.Submission result = service.submit(
                APPLICANT_ID,
                JOB_ID,
                RESUME_ID,
                "  " + KEY + "  ",
                TRACE_ID
        );

        assertThat(result.created()).isTrue();
        assertThat(result.application().id()).isEqualTo(APPLICATION_ID);
        assertThat(result.application().status())
                .isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(result.application().resumeSnapshot().skills())
                .extracting(ApplicantApplicationViews.Skill::name)
                .containsExactly("Java");

        ArgumentCaptor<ApplicationInsert> application =
                ArgumentCaptor.forClass(ApplicationInsert.class);
        verify(mapper).insertApplication(application.capture());
        assertThat(application.getValue().getApplicantId())
                .isEqualTo(APPLICANT_ID);
        assertThat(application.getValue().getCompanyId())
                .isEqualTo(COMPANY_ID);
        assertThat(application.getValue().getSourceResumeVersion())
                .isEqualTo(4);
        assertThat(application.getValue().getIdempotencyKey()).isEqualTo(KEY);

        ArgumentCaptor<SnapshotWrite> snapshot =
                ArgumentCaptor.forClass(SnapshotWrite.class);
        verify(mapper).insertSnapshot(snapshot.capture());
        assertThat(snapshot.getValue().snapshotJson()).isEqualTo(
                canonicalJson()
        );
        assertThat(snapshot.getValue().contentHash())
                .hasSize(64)
                .matches("[0-9a-f]{64}");

        ArgumentCaptor<EventWrite> event =
                ArgumentCaptor.forClass(EventWrite.class);
        verify(mapper).insertEvent(event.capture());
        assertThat(event.getValue().action())
                .isEqualTo(ApplicationAction.SUBMIT);
        assertThat(event.getValue().beforeStatus()).isNull();
        assertThat(event.getValue().afterVersion()).isZero();
        assertThat(event.getValue().actorType())
                .isEqualTo(ApplicationActorType.USER);
        assertThat(event.getValue().principalId()).isEqualTo(APPLICANT_ID);
    }

    @Test
    void canonicalSnapshotAndRequestHashAreDeterministic() {
        ApplicationSnapshotFactory.Snapshot first = snapshots.create(
                activeResume(),
                education(),
                experiences(),
                skills()
        );
        ApplicationSnapshotFactory.Snapshot second = snapshots.create(
                activeResume(),
                education(),
                experiences(),
                skills()
        );

        assertThat(first.json()).isEqualTo(canonicalJson());
        assertThat(second).isEqualTo(first);
        assertThat(snapshots.requestHash(JOB_ID, RESUME_ID))
                .isEqualTo(snapshots.requestHash(JOB_ID, RESUME_ID))
                .hasSize(64);
    }

    @Test
    void idempotentReplayRunsBeforeCurrentJobAndResumeChecks() {
        String hash = snapshots.requestHash(JOB_ID, RESUME_ID);
        RootRow existing = root(
                ApplicationStatus.SUBMITTED,
                0,
                hash,
                null
        );
        when(mapper.findByIdempotency(APPLICANT_ID, KEY))
                .thenReturn(existing);
        stubDetail(existing, canonicalJson(), submitEvent());

        ApplicantApplicationViews.Submission replay = service.submit(
                APPLICANT_ID,
                JOB_ID,
                RESUME_ID,
                KEY,
                TRACE_ID
        );

        assertThat(replay.created()).isFalse();
        assertThat(replay.application().id()).isEqualTo(APPLICATION_ID);
        verify(mapper, never()).findVisibleJobForUpdate(any(Long.class), any());
        verify(mapper, never()).findOwnedResumeForUpdate(
                APPLICANT_ID,
                RESUME_ID
        );
        verify(mapper, never()).insertApplication(any());
    }

    @Test
    void translatesIdempotencyAndApplicantJobUniqueness() {
        RootRow conflictingKey = root(
                ApplicationStatus.SUBMITTED,
                0,
                "0".repeat(64),
                null
        );
        when(mapper.findByIdempotency(APPLICANT_ID, KEY))
                .thenReturn(conflictingKey);
        assertCode(
                () -> service.submit(
                        APPLICANT_ID,
                        JOB_ID,
                        RESUME_ID,
                        KEY,
                        TRACE_ID
                ),
                "APPLICATION_IDEMPOTENCY_CONFLICT"
        );

        when(mapper.findByIdempotency(APPLICANT_ID, KEY))
                .thenReturn(null);
        when(mapper.findVisibleJobForUpdate(JOB_ID, NOW))
                .thenReturn(job());
        when(mapper.findOwnedResumeForUpdate(APPLICANT_ID, RESUME_ID))
                .thenReturn(activeResume());
        when(mapper.findEducation(RESUME_ID)).thenReturn(education());
        when(mapper.findExperiences(RESUME_ID)).thenReturn(experiences());
        when(mapper.findSkills(RESUME_ID)).thenReturn(skills());
        when(mapper.insertApplication(any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        when(mapper.findByApplicantAndJob(APPLICANT_ID, JOB_ID))
                .thenReturn(root(
                        ApplicationStatus.SUBMITTED,
                        0,
                        snapshots.requestHash(JOB_ID, RESUME_ID),
                        null
                ));

        assertCode(
                () -> service.submit(
                        APPLICANT_ID,
                        JOB_ID,
                        RESUME_ID,
                        KEY,
                        TRACE_ID
                ),
                "APPLICATION_ALREADY_EXISTS"
        );
        verify(mapper, never()).insertSnapshot(any());
    }

    @Test
    void rejectsHiddenJobForeignResumeAndInactiveResume() {
        when(mapper.findByIdempotency(APPLICANT_ID, KEY)).thenReturn(null);
        when(mapper.findVisibleJobForUpdate(JOB_ID, NOW)).thenReturn(null);
        assertCode(
                () -> service.submit(
                        APPLICANT_ID,
                        JOB_ID,
                        RESUME_ID,
                        KEY,
                        TRACE_ID
                ),
                "JOB_NOT_FOUND"
        );

        when(mapper.findVisibleJobForUpdate(JOB_ID, NOW)).thenReturn(job());
        when(mapper.findOwnedResumeForUpdate(APPLICANT_ID, RESUME_ID))
                .thenReturn(null);
        assertCode(
                () -> service.submit(
                        APPLICANT_ID,
                        JOB_ID,
                        RESUME_ID,
                        KEY,
                        TRACE_ID
                ),
                "RESUME_NOT_FOUND"
        );

        when(mapper.findOwnedResumeForUpdate(APPLICANT_ID, RESUME_ID))
                .thenReturn(new ResumeRow(
                        RESUME_ID,
                        APPLICANT_ID,
                        "草稿简历",
                        null,
                        "DRAFT",
                        "BASIC_01",
                        "测试求职者",
                        "13800138000",
                        "unit@example.test",
                        null,
                        null,
                        30,
                        0
                ));
        assertCode(
                () -> service.submit(
                        APPLICANT_ID,
                        JOB_ID,
                        RESUME_ID,
                        KEY,
                        TRACE_ID
                ),
                "APPLICATION_RESUME_NOT_ACTIVE"
        );
    }

    @Test
    void listsWithApplicantScopeAndWithdrawsByVersion() {
        ApplicantApplicationQuery query = ApplicantApplicationQuery.parse(
                "1",
                "20",
                "SUBMITTED",
                " 后端 "
        );
        RootRow submitted = root(
                ApplicationStatus.SUBMITTED,
                0,
                snapshots.requestHash(JOB_ID, RESUME_ID),
                null
        );
        when(mapper.count(APPLICANT_ID, query)).thenReturn(1L);
        when(mapper.findPage(APPLICANT_ID, query))
                .thenReturn(List.of(submitted));

        ApplicantApplicationViews.Page page = service.list(
                APPLICANT_ID,
                query
        );

        assertThat(page.total()).isOne();
        assertThat(page.items()).extracting(
                ApplicantApplicationViews.Summary::id
        ).containsExactly(APPLICATION_ID);
        assertThat(query.keyword()).isEqualTo("后端");
        verify(mapper).findPage(APPLICANT_ID, query);

        RootRow withdrawn = root(
                ApplicationStatus.WITHDRAWN,
                1,
                submitted.submissionRequestHash(),
                NOW
        );
        when(mapper.findOwnedForUpdate(APPLICANT_ID, APPLICATION_ID))
                .thenReturn(submitted);
        when(mapper.withdraw(any())).thenReturn(1);
        when(mapper.insertEvent(any())).thenReturn(1);
        when(mapper.findEventId(APPLICATION_ID, 1)).thenReturn(2L);
        stubDetail(
                withdrawn,
                canonicalJson(),
                submitEvent(),
                withdrawEvent()
        );

        ApplicantApplicationViews.Detail result = service.withdraw(
                APPLICANT_ID,
                APPLICATION_ID,
                0,
                "  已接受其他机会  ",
                TRACE_ID
        );

        assertThat(result.status()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(result.version()).isOne();
        assertThat(result.timeline()).extracting(
                ApplicantApplicationViews.Event::actorType
        ).containsOnly(ApplicationActorType.USER);
        ArgumentCaptor<WithdrawWrite> write =
                ArgumentCaptor.forClass(WithdrawWrite.class);
        verify(mapper).withdraw(write.capture());
        assertThat(write.getValue().beforeVersion()).isZero();
        assertThat(write.getValue().afterVersion()).isOne();
        assertThat(write.getValue().terminalAt()).isEqualTo(NOW);
        ArgumentCaptor<EventWrite> event =
                ArgumentCaptor.forClass(EventWrite.class);
        verify(mapper).insertEvent(event.capture());
        assertThat(event.getValue().reason()).isEqualTo("已接受其他机会");
    }

    private void stubFirstSubmission() {
        when(mapper.findByIdempotency(APPLICANT_ID, KEY)).thenReturn(null);
        when(mapper.findVisibleJobForUpdate(JOB_ID, NOW)).thenReturn(job());
        when(mapper.findOwnedResumeForUpdate(APPLICANT_ID, RESUME_ID))
                .thenReturn(activeResume());
        when(mapper.findEducation(RESUME_ID)).thenReturn(education());
        when(mapper.findExperiences(RESUME_ID)).thenReturn(experiences());
        when(mapper.findSkills(RESUME_ID)).thenReturn(skills());
        doAnswer(invocation -> {
            ApplicationInsert insert = invocation.getArgument(0);
            insert.setId(APPLICATION_ID);
            return 1;
        }).when(mapper).insertApplication(any());
        when(mapper.insertSnapshot(any())).thenReturn(1);
        when(mapper.insertEvent(any())).thenReturn(1);
        when(mapper.findEventId(APPLICATION_ID, 0)).thenReturn(1L);
        stubDetail(
                root(
                        ApplicationStatus.SUBMITTED,
                        0,
                        snapshots.requestHash(JOB_ID, RESUME_ID),
                        null
                ),
                canonicalJson(),
                submitEvent()
        );
    }

    private void stubDetail(
            RootRow root,
            String json,
            EventRow... events
    ) {
        when(mapper.findOwned(root.applicantId(), root.id()))
                .thenReturn(root);
        when(mapper.findSnapshot(root.id())).thenReturn(
                new SnapshotRow(
                        root.id(),
                        1,
                        json,
                        "a".repeat(64),
                        NOW
                )
        );
        when(mapper.findTimeline(root.id())).thenReturn(List.of(events));
    }

    private JobRow job() {
        return new JobRow(
                JOB_ID,
                COMPANY_ID,
                3,
                "Java 后端工程师",
                "测试科技有限公司"
        );
    }

    private ResumeRow activeResume() {
        return new ResumeRow(
                RESUME_ID,
                APPLICANT_ID,
                "后端求职简历",
                null,
                "ACTIVE",
                "BASIC_01",
                "测试求职者",
                "13800138000",
                "unit@example.test",
                "Java 后端工程师",
                null,
                100,
                4
        );
    }

    private List<EducationRow> education() {
        return List.of(new EducationRow(
                6501,
                "测试大学",
                "软件工程",
                null,
                "2022-09",
                null,
                true,
                null,
                0
        ));
    }

    private List<ExperienceRow> experiences() {
        return List.of(new ExperienceRow(
                7501,
                "测试公司",
                "后端实习生",
                "INTERNSHIP",
                "2025-07",
                "2025-09",
                false,
                null,
                0
        ));
    }

    private List<SkillRow> skills() {
        return List.of(new SkillRow(8501, "Java", 0));
    }

    private RootRow root(
            ApplicationStatus status,
            long version,
            String requestHash,
            Instant terminalAt
    ) {
        return new RootRow(
                APPLICATION_ID,
                APPLICANT_ID,
                COMPANY_ID,
                JOB_ID,
                RESUME_ID,
                4,
                3,
                "Java 后端工程师",
                "测试科技有限公司",
                status,
                version,
                KEY,
                requestHash,
                NOW,
                NOW,
                terminalAt
        );
    }

    private EventRow submitEvent() {
        return new EventRow(
                1,
                ApplicationAction.SUBMIT,
                null,
                ApplicationStatus.SUBMITTED,
                null,
                0,
                ApplicationActorType.USER,
                null,
                NOW
        );
    }

    private EventRow withdrawEvent() {
        return new EventRow(
                2,
                ApplicationAction.WITHDRAW,
                ApplicationStatus.SUBMITTED,
                ApplicationStatus.WITHDRAWN,
                0L,
                1,
                ApplicationActorType.USER,
                "已接受其他机会",
                NOW
        );
    }

    private String canonicalJson() {
        return "{\"title\":\"后端求职简历\",\"description\":null,"
                + "\"templateCode\":\"BASIC_01\",\"name\":\"测试求职者\","
                + "\"phone\":\"13800138000\",\"email\":\"unit@example.test\","
                + "\"targetPosition\":\"Java 后端工程师\",\"avatarUrl\":null,"
                + "\"completeness\":100,\"education\":[{\"id\":6501,"
                + "\"schoolName\":\"测试大学\",\"majorName\":\"软件工程\","
                + "\"degree\":null,\"startMonth\":\"2022-09\","
                + "\"endMonth\":null,\"current\":true,\"description\":null,"
                + "\"sortOrder\":0}],\"experiences\":[{\"id\":7501,"
                + "\"companyName\":\"测试公司\",\"position\":\"后端实习生\","
                + "\"employmentType\":\"INTERNSHIP\",\"startMonth\":\"2025-07\","
                + "\"endMonth\":\"2025-09\",\"current\":false,"
                + "\"description\":null,\"sortOrder\":0}],"
                + "\"skills\":[{\"id\":8501,\"name\":\"Java\","
                + "\"sortOrder\":0}]}";
    }

    private void assertCode(Runnable operation, String code) {
        assertThatThrownBy(operation::run)
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(
                        ((ApiException) exception).code()
                ).isEqualTo(code));
    }
}
