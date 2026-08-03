package com.careercompanion.application;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("identity")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(
        named = "CAREERCOMPANION_RUN_MYSQL_IT",
        matches = "true"
)
class EnterpriseApplicationMySqlIT {

    private static final String PASSWORD = "LocalDemo123!";
    private static final long COMPANY_ALPHA = 2901L;
    private static final long ENTERPRISE_ALPHA = 2911L;
    private static final long APPLICANT_ALPHA = 1901L;

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeAll
    void seedFixtures() {
        String bcrypt = passwordEncoder.encode(PASSWORD);
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm,
                     nickname, status)
                VALUES
                    (1901, 'enterprise-applicant-alpha', ?, 'BCRYPT',
                     'Candidate Alpha', 'ACTIVE'),
                    (1902, 'enterprise-applicant-beta', ?, 'BCRYPT',
                     'Candidate Beta', 'ACTIVE')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status,
                     submitted_at)
                VALUES
                    (2901, 'Enterprise Application Alpha', 'Internet',
                     'Hangzhou', 3, 'APPROVED',
                     '2026-01-01 00:00:00.000'),
                    (2902, 'Enterprise Application Beta', 'Internet',
                     'Shanghai', 3, 'APPROVED',
                     '2026-01-01 00:00:00.000'),
                    (2903, 'Enterprise Application Pending', 'Internet',
                     'Beijing', 3, 'PENDING_REVIEW',
                     '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm,
                     company_id, status)
                VALUES
                    (2911, 'application-enterprise-alpha', ?, 'BCRYPT',
                     2901, 'ACTIVE'),
                    (2912, 'application-enterprise-beta', ?, 'BCRYPT',
                     2902, 'ACTIVE'),
                    (2913, 'application-enterprise-pending', ?, 'BCRYPT',
                     2903, 'PENDING_REVIEW')
                """, bcrypt, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm,
                     nickname, role_code, status)
                VALUES
                    (3901, 'enterprise-application-admin', ?, 'BCRYPT',
                     'Admin', 'ADMIN', 'ACTIVE')
                """, bcrypt);
        seedJobs();
        seedApplication(
                49001,
                APPLICANT_ALPHA,
                COMPANY_ALPHA,
                39001,
                "Candidate Alpha",
                "candidate-alpha@example.test",
                "SUBMITTED",
                0,
                "2026-07-28 00:00:01.000"
        );
        seedApplication(
                49002,
                APPLICANT_ALPHA,
                COMPANY_ALPHA,
                39002,
                "Candidate Alpha",
                "candidate-alpha@example.test",
                "SCREENING",
                1,
                "2026-07-28 00:00:02.000"
        );
        seedApplication(
                49003,
                1902,
                2902,
                39003,
                "Candidate Beta",
                "candidate-beta@example.test",
                "SUBMITTED",
                0,
                "2026-07-28 00:00:03.000"
        );
        seedApplication(
                49011,
                APPLICANT_ALPHA,
                COMPANY_ALPHA,
                39011,
                "Progress Candidate",
                "progress@example.test",
                "SUBMITTED",
                0,
                "2026-07-28 00:00:11.000"
        );
        seedApplication(
                49012,
                APPLICANT_ALPHA,
                COMPANY_ALPHA,
                39012,
                "Reject Candidate",
                "reject@example.test",
                "SUBMITTED",
                0,
                "2026-07-28 00:00:12.000"
        );
        seedApplication(
                49013,
                APPLICANT_ALPHA,
                COMPANY_ALPHA,
                39013,
                "Concurrent Candidate",
                "concurrent@example.test",
                "SUBMITTED",
                0,
                "2026-07-28 00:00:13.000"
        );
        seedApplication(
                49014,
                APPLICANT_ALPHA,
                COMPANY_ALPHA,
                39014,
                "Rollback Candidate",
                "rollback@example.test",
                "SUBMITTED",
                0,
                "2026-07-28 00:00:14.000"
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void listsFiltersAndReadsOnlyTheSubmittedSnapshot() {
        String token = login(
                "ENTERPRISE",
                "application-enterprise-alpha"
        );
        ResponseEntity<Map> filtered = exchange(
                "/api/enterprise/applications?status=SUBMITTED"
                        + "&jobId=39001&keyword=Candidate",
                HttpMethod.GET,
                token,
                null
        );

        assertThat(filtered.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> page = data(filtered);
        assertThat(number(page, "total")).isOne();
        List<Map<String, Object>> items =
                (List<Map<String, Object>>) page.get("items");
        assertThat(items).singleElement().satisfies(item -> {
            assertThat(item)
                    .containsEntry("id", 49001)
                    .containsEntry("jobId", 39001)
                    .containsEntry("applicantName", "Candidate Alpha")
                    .containsEntry(
                            "email",
                            "candidate-alpha@example.test"
                    )
                    .containsEntry("targetPosition", "Backend Engineer")
                    .containsEntry("completeness", 100);
        });

        Map<String, Object> empty = data(exchange(
                "/api/enterprise/applications?jobId=39003",
                HttpMethod.GET,
                token,
                null
        ));
        assertThat(number(empty, "total")).isZero();

        ResponseEntity<Map> response = exchange(
                "/api/enterprise/applications/49001",
                HttpMethod.GET,
                token,
                null
        );
        Map<String, Object> detail = data(response);
        Map<String, Object> snapshot =
                (Map<String, Object>) detail.get("resumeSnapshot");
        assertThat(snapshot)
                .containsEntry("name", "Candidate Alpha")
                .containsEntry("phone", "+8613800001901")
                .containsEntry("title", "Candidate Snapshot Resume");
        assertThat((List<?>) snapshot.get("education")).hasSize(1);
        List<Map<String, Object>> timeline =
                (List<Map<String, Object>>) detail.get("timeline");
        assertThat(timeline).singleElement().satisfies(event -> {
            assertThat(event)
                    .containsEntry("action", "SUBMIT")
                    .containsEntry("actorType", "USER");
            assertThat(event).doesNotContainKey("principalId");
        });
        assertThat(response.getBody().toString())
                .doesNotContain("principalId");
    }

    @Test
    void advancesScreeningInterviewAndOfferInOrder() {
        String token = login(
                "ENTERPRISE",
                "application-enterprise-alpha"
        );

        assertTransition(
                transition(token, 49011, "SCREENING", 0, null),
                "SCREENING",
                1
        );
        assertTransition(
                transition(token, 49011, "INTERVIEW", 1, null),
                "INTERVIEW",
                2
        );
        assertTransition(
                transition(token, 49011, "OFFER", 2, null),
                "OFFER",
                3
        );
        assertError(
                transition(token, 49011, "REJECTED", 3, "too late"),
                HttpStatus.CONFLICT,
                "APPLICATION_STATE_CONFLICT"
        );
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM job_application WHERE id=49011",
                String.class
        )).isEqualTo("OFFER");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM application_event_record
                WHERE application_id=49011
                """,
                Integer.class
        )).isEqualTo(4);
        assertThat(jdbcTemplate.queryForList(
                """
                SELECT action FROM application_event_record
                WHERE application_id=49011
                ORDER BY after_version
                """,
                String.class
        )).containsExactly(
                "SUBMIT",
                "START_SCREENING",
                "ENTER_INTERVIEW",
                "MAKE_OFFER"
        );
    }

    @Test
    void enforcesTargetReasonStateAndVersionContracts() {
        String token = login(
                "ENTERPRISE",
                "application-enterprise-alpha"
        );
        assertError(
                transition(token, 49012, "REJECTED", 0, null),
                HttpStatus.BAD_REQUEST,
                "APPLICATION_REJECTION_REASON_REQUIRED"
        );
        assertError(
                transition(
                        token,
                        49012,
                        "REJECTED",
                        0,
                        "x".repeat(501)
                ),
                HttpStatus.BAD_REQUEST,
                "APPLICATION_REJECTION_REASON_REQUIRED"
        );
        assertError(
                transition(
                        token,
                        49012,
                        "SCREENING",
                        0,
                        "not accepted here"
                ),
                HttpStatus.BAD_REQUEST,
                "APPLICATION_VALIDATION_FAILED"
        );
        assertError(
                transition(token, 49012, "OFFER", 0, null),
                HttpStatus.CONFLICT,
                "APPLICATION_STATE_CONFLICT"
        );
        assertError(
                transition(token, 49012, "WITHDRAWN", 0, null),
                HttpStatus.BAD_REQUEST,
                "APPLICATION_VALIDATION_FAILED"
        );

        assertTransition(
                transition(
                        token,
                        49012,
                        "REJECTED",
                        0,
                        "  Experience mismatch  "
                ),
                "REJECTED",
                1
        );
        assertError(
                transition(
                        token,
                        49012,
                        "REJECTED",
                        0,
                        "Experience mismatch"
                ),
                HttpStatus.CONFLICT,
                "APPLICATION_VERSION_CONFLICT"
        );
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT reason FROM application_event_record
                WHERE application_id=49012 AND after_version=1
                """,
                String.class
        )).isEqualTo("Experience mismatch");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT terminal_at IS NOT NULL FROM job_application
                WHERE id=49012
                """,
                Boolean.class
        )).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM application_event_record
                WHERE application_id=49012
                """,
                Integer.class
        )).isEqualTo(2);
    }

    @Test
    void enforcesAuthenticationRoleQualificationAndCompanyOwnership() {
        assertError(
                exchange(
                        "/api/enterprise/applications",
                        HttpMethod.GET,
                        null,
                        null
                ),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );
        assertError(
                exchange(
                        "/api/enterprise/applications",
                        HttpMethod.GET,
                        login("USER", "enterprise-applicant-alpha"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/enterprise/applications",
                        HttpMethod.GET,
                        login("ADMIN", "enterprise-application-admin"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/enterprise/applications",
                        HttpMethod.GET,
                        login(
                                "ENTERPRISE",
                                "application-enterprise-pending"
                        ),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        String beta = login(
                "ENTERPRISE",
                "application-enterprise-beta"
        );
        assertError(
                exchange(
                        "/api/enterprise/applications/49001",
                        HttpMethod.GET,
                        beta,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "APPLICATION_NOT_FOUND"
        );
        assertError(
                transition(beta, 49001, "SCREENING", 0, null),
                HttpStatus.NOT_FOUND,
                "APPLICATION_NOT_FOUND"
        );
        assertError(
                exchange(
                        "/api/enterprise/applications/not-a-number",
                        HttpMethod.GET,
                        beta,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "APPLICATION_VALIDATION_FAILED"
        );
    }

    @Test
    void permitsOnlyOneConcurrentTransitionForOneVersion() throws Exception {
        String token = login(
                "ENTERPRISE",
                "application-enterprise-alpha"
        );
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> transition(
                            token,
                            49013,
                            "SCREENING",
                            0,
                            null
                    ),
                    () -> transition(
                            token,
                            49013,
                            "SCREENING",
                            0,
                            null
                    )
            );
            List<ResponseEntity<Map>> responses = invoke(executor, calls);

            assertThat(responses)
                    .extracting(ResponseEntity::getStatusCode)
                    .containsExactlyInAnyOrder(
                            HttpStatus.OK,
                            HttpStatus.CONFLICT
                    );
            ResponseEntity<Map> conflict = responses.stream()
                    .filter(response ->
                            response.getStatusCode() == HttpStatus.CONFLICT)
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.getBody()).containsEntry(
                    "code",
                    "APPLICATION_VERSION_CONFLICT"
            );
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT version FROM job_application WHERE id=49013",
                    Long.class
            )).isOne();
            assertThat(jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM application_event_record
                    WHERE application_id=49013
                    """,
                    Integer.class
            )).isEqualTo(2);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rollsBackRootTransitionWhenEventInsertFails() {
        String token = login(
                "ENTERPRISE",
                "application-enterprise-alpha"
        );
        jdbcTemplate.execute("""
                CREATE TRIGGER trg_task0025_event_insert_fail
                BEFORE INSERT ON application_event_record
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'task-0025 event failure injection'
                """);
        try {
            assertError(
                    transition(token, 49014, "SCREENING", 0, null),
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "INTERNAL_ERROR"
            );
        } finally {
            jdbcTemplate.execute(
                    "DROP TRIGGER IF EXISTS trg_task0025_event_insert_fail"
            );
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM job_application WHERE id=49014",
                String.class
        )).isEqualTo("SUBMITTED");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT version FROM job_application WHERE id=49014",
                Long.class
        )).isZero();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM application_event_record
                WHERE application_id=49014
                """,
                Integer.class
        )).isOne();
    }

    private void seedJobs() {
        for (long jobId : List.of(
                39001L,
                39002L,
                39003L,
                39011L,
                39012L,
                39013L,
                39014L
        )) {
            long companyId = jobId == 39003L ? 2902L : COMPANY_ALPHA;
            jdbcTemplate.update("""
                    INSERT INTO job_position (
                        id, company_id, title, employment_type, city,
                        salary_min, salary_max, experience_level,
                        education_level, description, requirements,
                        lifecycle_status, version, content_version,
                        submitted_content_version, approved_content_version,
                        submitted_at, published_at, expires_at
                    ) VALUES (
                        ?, ?, ?, 'FULL_TIME', 'Hangzhou',
                        15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                        'Build stable enterprise application services.',
                        'Know Java Spring Boot and MySQL well.',
                        'PUBLISHED', 1, 0, 0, 0,
                        '2026-01-01 00:00:00.000',
                        '2026-01-02 00:00:00.000',
                        '2027-07-28 00:00:00.000'
                    )
                    """,
                    jobId,
                    companyId,
                    "Enterprise Application Job " + jobId
            );
        }
    }

    private void seedApplication(
            long applicationId,
            long applicantId,
            long companyId,
            long jobId,
            String applicantName,
            String email,
            String status,
            long version,
            String submittedAt
    ) {
        String updatedAt = version == 0
                ? submittedAt
                : "2026-07-28 00:10:00.000";
        jdbcTemplate.update("""
                INSERT INTO job_application (
                    id, applicant_id, company_id, job_id, source_resume_id,
                    source_resume_version, job_content_version,
                    job_title_snapshot, company_name_snapshot, status,
                    version, idempotency_key, submission_request_hash,
                    submitted_at, updated_at, terminal_at
                ) VALUES (
                    ?, ?, ?, ?, NULL, 0, 0, ?, ?, ?, ?,
                    ?, ?, ?, ?, NULL
                )
                """,
                applicationId,
                applicantId,
                companyId,
                jobId,
                "Enterprise Application Job " + jobId,
                companyId == COMPANY_ALPHA
                        ? "Enterprise Application Alpha"
                        : "Enterprise Application Beta",
                status,
                version,
                "ent-app-" + applicationId,
                "a".repeat(64),
                submittedAt,
                updatedAt
        );
        String snapshotJson = """
                {
                  "title":"Candidate Snapshot Resume",
                  "description":"Immutable submitted content",
                  "templateCode":"BASIC_01",
                  "name":"%s",
                  "phone":"+8613800001901",
                  "email":"%s",
                  "targetPosition":"Backend Engineer",
                  "avatarUrl":null,
                  "completeness":100,
                  "education":[{
                    "id":6901,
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
                  "skills":[{"id":8901,"name":"Java","sortOrder":0}]
                }
                """.formatted(applicantName, email);
        jdbcTemplate.update("""
                INSERT INTO application_resume_snapshot (
                    application_id, schema_version, resume_title,
                    template_code, applicant_name, phone, email,
                    target_position, avatar_url, completeness,
                    snapshot_json, content_hash, created_at
                ) VALUES (
                    ?, 1, 'Candidate Snapshot Resume', 'BASIC_01',
                    ?, '+8613800001901', ?, 'Backend Engineer', NULL, 100,
                    CAST(? AS JSON), ?, ?
                )
                """,
                applicationId,
                applicantName,
                email,
                snapshotJson,
                "b".repeat(64),
                submittedAt
        );
        insertEvent(
                applicationId,
                "SUBMIT",
                null,
                "SUBMITTED",
                null,
                0L,
                "USER",
                applicantId,
                null,
                submittedAt
        );
        if ("SCREENING".equals(status)) {
            insertEvent(
                    applicationId,
                    "START_SCREENING",
                    "SUBMITTED",
                    "SCREENING",
                    0L,
                    1L,
                    "ENTERPRISE",
                    ENTERPRISE_ALPHA,
                    null,
                    updatedAt
            );
        }
    }

    private void insertEvent(
            long applicationId,
            String action,
            String beforeStatus,
            String afterStatus,
            Long beforeVersion,
            long afterVersion,
            String principalType,
            long principalId,
            String reason,
            String occurredAt
    ) {
        jdbcTemplate.update("""
                INSERT INTO application_event_record (
                    application_id, action, before_status, after_status,
                    before_version, after_version, principal_type,
                    principal_id, reason, occurred_at, trace_id
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                applicationId,
                action,
                beforeStatus,
                afterStatus,
                beforeVersion,
                afterVersion,
                principalType,
                principalId,
                reason,
                occurredAt,
                "seed-" + applicationId + "-" + afterVersion
        );
    }

    private ResponseEntity<Map> transition(
            String token,
            long applicationId,
            String targetStatus,
            long version,
            String reason
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("targetStatus", targetStatus);
        payload.put("version", version);
        if (reason != null) {
            payload.put("reason", reason);
        }
        return exchange(
                "/api/enterprise/applications/" + applicationId
                        + "/transitions",
                HttpMethod.POST,
                token,
                payload
        );
    }

    private List<ResponseEntity<Map>> invoke(
            ExecutorService executor,
            List<Callable<ResponseEntity<Map>>> calls
    ) throws InterruptedException {
        List<ResponseEntity<Map>> responses = new ArrayList<>();
        executor.invokeAll(calls).forEach(future -> {
            try {
                responses.add(future.get());
            } catch (Exception exception) {
                throw new AssertionError(exception);
            }
        });
        return responses;
    }

    @SuppressWarnings("unchecked")
    private String login(String principalType, String username) {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/auth/login",
                Map.of(
                        "principalType", principalType,
                        "username", username,
                        "password", PASSWORD
                ),
                Map.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return (String) response.getBody().get("accessToken");
    }

    private ResponseEntity<Map> exchange(
            String path,
            HttpMethod method,
            String token,
            Map<String, Object> payload
    ) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return restTemplate.exchange(
                path,
                method,
                new HttpEntity<>(payload, headers),
                Map.class
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> data(ResponseEntity<Map> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody())
                .containsEntry("code", "OK")
                .containsEntry("message", "Success");
        assertThat(response.getBody().get("traceId")).isNotNull();
        return (Map<String, Object>) response.getBody().get("data");
    }

    private void assertTransition(
            ResponseEntity<Map> response,
            String status,
            long version
    ) {
        Map<String, Object> detail = data(response);
        assertThat(detail)
                .containsEntry("status", status)
                .containsEntry("version", (int) version);
    }

    private void assertError(
            ResponseEntity<Map> response,
            HttpStatus expectedStatus,
            String expectedCode
    ) {
        assertThat(response.getStatusCode()).isEqualTo(expectedStatus);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsEntry("code", expectedCode);
        assertThat(response.getBody().get("traceId")).isNotNull();
    }

    private long number(Map<?, ?> source, String key) {
        return ((Number) source.get(key)).longValue();
    }
}
