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
class ApplicantApplicationMySqlIT {

    private static final String PASSWORD = "LocalDemo123!";
    private static final long ALPHA_ID = 1801L;
    private static final long BETA_ID = 1802L;
    private static final long COMPANY_ID = 2801L;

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
                    (id, username, password_hash, password_algorithm, nickname, status)
                VALUES
                    (1801, 'application-alpha', ?, 'BCRYPT', 'Alpha', 'ACTIVE'),
                    (1802, 'application-beta', ?, 'BCRYPT', 'Beta', 'ACTIVE')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (3801, 'application-admin', ?, 'BCRYPT', 'Admin',
                     'ADMIN', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status,
                     submitted_at)
                VALUES
                    (2801, 'Application Approved Company', 'Internet',
                     'Hangzhou', 3, 'APPROVED', '2026-01-01 00:00:00.000'),
                    (2802, 'Application Inactive Company', 'Internet',
                     'Shanghai', 3, 'APPROVED', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm,
                     company_id, status)
                VALUES
                    (2811, 'application-enterprise', ?, 'BCRYPT', 2801, 'ACTIVE'),
                    (2812, 'application-enterprise-pending', ?, 'BCRYPT',
                     2802, 'PENDING_REVIEW')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO applicant_resume (
                    id, applicant_id, title, description, status, is_default,
                    template_code, name, phone, email, target_position,
                    avatar_url, completeness, version
                ) VALUES
                    (5801, 1801, 'Alpha Full Resume', 'Original snapshot body',
                     'ACTIVE', 1, 'BASIC_01', 'Alpha Applicant',
                     '+8613800001801', 'alpha@app.test', 'Java Backend', NULL,
                     100, 3),
                    (5802, 1801, 'Alpha Draft Resume', NULL,
                     'DRAFT', 0, 'CREATIVE_01', 'Alpha Applicant',
                     '+8613800001801', 'alpha@app.test', NULL, NULL, 30, 0),
                    (5803, 1802, 'Beta Private Resume', 'Private resume',
                     'ACTIVE', 1, 'BUSINESS_01', 'Beta Applicant',
                     '+8613800001802', 'beta@app.test', 'Java Backend', NULL,
                     100, 0),
                    (5804, 1801, 'Concurrent Submit Resume', NULL,
                     'ACTIVE', 0, 'BASIC_01', 'Alpha Applicant',
                     '+8613800001801', 'alpha@app.test', 'Backend', NULL,
                     30, 0),
                    (5805, 1801, 'Idempotency Resume', NULL,
                     'ACTIVE', 0, 'BASIC_01', 'Alpha Applicant',
                     '+8613800001801', 'alpha@app.test', 'Backend', NULL,
                     30, 0),
                    (5806, 1801, 'Concurrent Withdraw Resume', NULL,
                     'ACTIVE', 0, 'BASIC_01', 'Alpha Applicant',
                     '+8613800001801', 'alpha@app.test', 'Backend', NULL,
                     30, 0),
                    (5807, 1801, 'Rollback Resume', NULL,
                     'ACTIVE', 0, 'BASIC_01', 'Alpha Applicant',
                     '+8613800001801', 'alpha@app.test', 'Backend', NULL,
                     30, 0)
                """);
        jdbcTemplate.update("""
                INSERT INTO resume_education (
                    id, resume_id, school_name, major_name, degree,
                    start_month, end_month, is_current, description, sort_order
                ) VALUES (
                    6801, 5801, 'Example University', 'Software Engineering',
                    'Bachelor', '2022-09', '2026-06', 0, NULL, 0
                )
                """);
        jdbcTemplate.update("""
                INSERT INTO resume_experience (
                    id, resume_id, company_name, position, employment_type,
                    start_month, end_month, is_current, description, sort_order
                ) VALUES (
                    7801, 5801, 'Example Technology', 'Backend Intern',
                    'INTERNSHIP', '2025-07', '2025-09', 0,
                    'Built backend services', 0
                )
                """);
        jdbcTemplate.update("""
                INSERT INTO resume_skill (id, resume_id, skill_name, sort_order)
                VALUES
                    (8801, 5801, 'Java', 0),
                    (8802, 5801, 'Spring Boot', 1)
                """);
        jdbcTemplate.update("""
                INSERT INTO job_position (
                    id, company_id, title, employment_type, city,
                    salary_min, salary_max, experience_level, education_level,
                    description, requirements, lifecycle_status, version,
                    content_version, submitted_content_version,
                    approved_content_version, submitted_at, published_at,
                    expires_at
                ) VALUES
                    (38001, 2801, 'Snapshot Java Backend Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'Build stable application backend services.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 3, 2, 2, 2,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-28 00:00:00.000'),
                    (38002, 2801, 'Idempotent Backend Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'Build idempotent recruitment services.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-28 00:00:00.000'),
                    (38003, 2801, 'Hidden Draft Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'This job must not accept applications.',
                     'Know Java Spring Boot and MySQL well.',
                     'DRAFT', 0, 0, NULL, NULL, NULL, NULL,
                     '2027-07-28 00:00:00.000'),
                    (38004, 2801, 'Resume Boundary Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'Validate resume ownership and status.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-28 00:00:00.000'),
                    (38005, 2801, 'Concurrent Submit Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'Validate concurrent application submission.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-28 00:00:00.000'),
                    (38006, 2801, 'Concurrent Withdraw Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'Validate concurrent application withdrawal.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-28 00:00:00.000'),
                    (38007, 2802, 'Inactive Company Engineer', 'FULL_TIME',
                     'Shanghai', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'This company account is not active.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-28 00:00:00.000'),
                    (38008, 2801, 'Expired Application Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'This job is already expired.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2026-01-03 00:00:00.000'),
                    (38009, 2801, 'Beta Application Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'Provide a foreign application for ownership tests.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-28 00:00:00.000'),
                    (38010, 2801, 'Rollback Application Engineer', 'FULL_TIME',
                     'Hangzhou', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
                     'Validate transaction rollback for application facts.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-28 00:00:00.000')
                """);
    }

    @Test
    @SuppressWarnings("unchecked")
    void submitsListsReadsWithdrawsAndPreservesDeletedResumeSnapshot() {
        String token = login("USER", "application-alpha");
        ResponseEntity<Map> created = submit(
                token,
                "mysql-main-0001",
                38001,
                5801
        );

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> detail = data(created);
        long applicationId = number(detail, "id");
        assertThat(detail)
                .containsEntry("status", "SUBMITTED")
                .containsEntry("version", 0)
                .containsEntry("jobTitle", "Snapshot Java Backend Engineer")
                .containsEntry("companyId", (int) COMPANY_ID);
        Map<String, Object> snapshot =
                (Map<String, Object>) detail.get("resumeSnapshot");
        assertThat(snapshot)
                .containsEntry("title", "Alpha Full Resume")
                .containsEntry("description", "Original snapshot body")
                .containsEntry("contentHash",
                        jdbcTemplate.queryForObject(
                                """
                                SELECT content_hash
                                FROM application_resume_snapshot
                                WHERE application_id = ?
                                """,
                                String.class,
                                applicationId
                        ));
        assertThat((List<?>) snapshot.get("education")).hasSize(1);
        assertThat((List<?>) snapshot.get("experiences")).hasSize(1);
        assertThat((List<?>) snapshot.get("skills")).hasSize(2);
        Map<String, Object> firstEvent =
                (Map<String, Object>) ((List<?>) detail.get("timeline")).get(0);
        assertThat(firstEvent)
                .containsEntry("action", "SUBMIT")
                .containsEntry("actorType", "USER");
        assertThat(firstEvent).doesNotContainKeys("principalId", "traceId");

        ResponseEntity<Map> list = exchange(
                "/api/applicant/applications?page=1&size=20"
                        + "&status=SUBMITTED&keyword=Snapshot",
                HttpMethod.GET,
                token,
                null,
                null
        );
        Map<String, Object> page = data(list);
        assertThat(page).containsEntry("total", 1);
        assertThat((List<?>) page.get("items")).hasSize(1);

        ResponseEntity<Map> withdrawn = exchange(
                "/api/applicant/applications/" + applicationId + "/withdraw",
                HttpMethod.POST,
                token,
                Map.of("version", 0, "reason", "  Accepted another role  "),
                null
        );
        assertThat(withdrawn.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(withdrawn))
                .containsEntry("status", "WITHDRAWN")
                .containsEntry("version", 1);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM application_event_record
                WHERE application_id = ?
                """,
                Integer.class,
                applicationId
        )).isEqualTo(2);

        Map<String, Object> immutableSnapshot =
                new LinkedHashMap<>((Map<String, Object>) data(withdrawn)
                        .get("resumeSnapshot"));
        jdbcTemplate.update(
                "UPDATE applicant_resume SET title='Changed Later' WHERE id=5801"
        );
        jdbcTemplate.update("DELETE FROM applicant_resume WHERE id=5801");
        ResponseEntity<Map> afterDelete = exchange(
                "/api/applicant/applications/" + applicationId,
                HttpMethod.GET,
                token,
                null,
                null
        );
        assertThat(data(afterDelete).get("resumeSnapshot"))
                .isEqualTo(immutableSnapshot);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT source_resume_id FROM job_application WHERE id=?",
                Long.class,
                applicationId
        )).isNull();
    }

    @Test
    void enforcesIdempotencyBeforeCurrentResourceState() {
        String token = login("USER", "application-alpha");
        ResponseEntity<Map> created = submit(
                token,
                "mysql-idem-0001",
                38002,
                5805
        );
        long applicationId = number(data(created), "id");

        assertError(
                submit(token, "mysql-idem-0002", 38002, 5805),
                HttpStatus.CONFLICT,
                "APPLICATION_ALREADY_EXISTS"
        );
        assertError(
                submit(token, "mysql-idem-0001", 38002, 5802),
                HttpStatus.CONFLICT,
                "APPLICATION_IDEMPOTENCY_CONFLICT"
        );

        jdbcTemplate.update("""
                UPDATE job_position
                SET lifecycle_status='OFFLINE',
                    offline_at=CURRENT_TIMESTAMP(3),
                    version=version+1
                WHERE id=38002
                """);
        jdbcTemplate.update("""
                UPDATE applicant_resume SET status='DRAFT', version=version+1
                WHERE id=5805
                """);
        ResponseEntity<Map> replay = submit(
                token,
                "mysql-idem-0001",
                38002,
                5805
        );

        assertThat(replay.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(number(data(replay), "id")).isEqualTo(applicationId);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_application WHERE job_id=38002",
                Integer.class
        )).isOne();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM application_event_record
                WHERE application_id=?
                """,
                Integer.class,
                applicationId
        )).isOne();
    }

    @Test
    void rejectsInvisibleForeignInactiveAndUnauthorizedRequests() {
        String alpha = login("USER", "application-alpha");
        assertError(
                submit(alpha, "mysql-boundary-01", 38003, 5804),
                HttpStatus.NOT_FOUND,
                "JOB_NOT_FOUND"
        );
        assertError(
                submit(alpha, "mysql-boundary-02", 38007, 5804),
                HttpStatus.NOT_FOUND,
                "JOB_NOT_FOUND"
        );
        assertError(
                submit(alpha, "mysql-boundary-03", 38008, 5804),
                HttpStatus.NOT_FOUND,
                "JOB_NOT_FOUND"
        );
        assertError(
                submit(alpha, "mysql-boundary-04", 38004, 5803),
                HttpStatus.NOT_FOUND,
                "RESUME_NOT_FOUND"
        );
        assertError(
                submit(alpha, "mysql-boundary-05", 38004, 5802),
                HttpStatus.CONFLICT,
                "APPLICATION_RESUME_NOT_ACTIVE"
        );
        assertError(
                exchange(
                        "/api/applicant/applications",
                        HttpMethod.GET,
                        null,
                        null,
                        null
                ),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );
        assertError(
                exchange(
                        "/api/applicant/applications",
                        HttpMethod.GET,
                        login("ENTERPRISE", "application-enterprise"),
                        null,
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/applicant/applications",
                        HttpMethod.GET,
                        login("ADMIN", "application-admin"),
                        null,
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );

        String beta = login("USER", "application-beta");
        long betaApplicationId = number(data(submit(
                beta,
                "mysql-beta-0001",
                38009,
                5803
        )), "id");
        assertError(
                exchange(
                        "/api/applicant/applications/" + betaApplicationId,
                        HttpMethod.GET,
                        alpha,
                        null,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "APPLICATION_NOT_FOUND"
        );
        assertError(
                exchange(
                        "/api/applicant/applications/not-a-number",
                        HttpMethod.GET,
                        alpha,
                        null,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "APPLICATION_VALIDATION_FAILED"
        );
    }

    @Test
    void permitsOnlyOneConcurrentFirstSubmission() throws Exception {
        String token = login("USER", "application-alpha");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> submit(
                            token,
                            "mysql-concurrent-a",
                            38005,
                            5804
                    ),
                    () -> submit(
                            token,
                            "mysql-concurrent-b",
                            38005,
                            5804
                    )
            );
            List<ResponseEntity<Map>> responses = invoke(executor, calls);

            assertThat(responses)
                    .extracting(ResponseEntity::getStatusCode)
                    .containsExactlyInAnyOrder(
                            HttpStatus.CREATED,
                            HttpStatus.CONFLICT
                    );
            ResponseEntity<Map> conflict = responses.stream()
                    .filter(response ->
                            response.getStatusCode() == HttpStatus.CONFLICT)
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.getBody()).containsEntry(
                    "code",
                    "APPLICATION_ALREADY_EXISTS"
            );
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM job_application WHERE job_id=38005",
                    Integer.class
            )).isOne();
            assertThat(jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM application_resume_snapshot s
                    JOIN job_application a ON a.id=s.application_id
                    WHERE a.job_id=38005
                    """,
                    Integer.class
            )).isOne();
            assertThat(jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM application_event_record e
                    JOIN job_application a ON a.id=e.application_id
                    WHERE a.job_id=38005
                    """,
                    Integer.class
            )).isOne();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void permitsOnlyOneConcurrentWithdrawalForOneVersion() throws Exception {
        String token = login("USER", "application-alpha");
        long applicationId = number(data(submit(
                token,
                "mysql-withdraw-01",
                38006,
                5806
        )), "id");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> exchange(
                            "/api/applicant/applications/" + applicationId
                                    + "/withdraw",
                            HttpMethod.POST,
                            token,
                            Map.of("version", 0),
                            null
                    ),
                    () -> exchange(
                            "/api/applicant/applications/" + applicationId
                                    + "/withdraw",
                            HttpMethod.POST,
                            token,
                            Map.of("version", 0, "reason", "second"),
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
                    "SELECT version FROM job_application WHERE id=?",
                    Long.class,
                    applicationId
            )).isOne();
            assertThat(jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM application_event_record
                    WHERE application_id=?
                    """,
                    Integer.class,
                    applicationId
            )).isEqualTo(2);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rollsBackApplicationWhenSnapshotInsertFails() {
        String token = login("USER", "application-alpha");
        jdbcTemplate.execute("""
                CREATE TRIGGER trg_task0024_snapshot_insert_fail
                BEFORE INSERT ON application_resume_snapshot
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'task-0024 snapshot failure injection'
                """);
        try {
            assertError(
                    submit(token, "mysql-rollback-01", 38010, 5807),
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "INTERNAL_ERROR"
            );
        } finally {
            jdbcTemplate.execute(
                    "DROP TRIGGER IF EXISTS trg_task0024_snapshot_insert_fail"
            );
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_application WHERE job_id=38010",
                Integer.class
        )).isZero();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM application_resume_snapshot s
                JOIN job_application a ON a.id=s.application_id
                WHERE a.job_id=38010
                """,
                Integer.class
        )).isZero();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM application_event_record e
                JOIN job_application a ON a.id=e.application_id
                WHERE a.job_id=38010
                """,
                Integer.class
        )).isZero();
    }

    private ResponseEntity<Map> submit(
            String token,
            String idempotencyKey,
            long jobId,
            long resumeId
    ) {
        return exchange(
                "/api/applicant/applications",
                HttpMethod.POST,
                token,
                Map.of("jobId", jobId, "resumeId", resumeId),
                idempotencyKey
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
            Map<String, Object> payload,
            String idempotencyKey
    ) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        if (idempotencyKey != null) {
            headers.set("Idempotency-Key", idempotencyKey);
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
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody())
                .containsEntry("code", "OK")
                .containsEntry("message", "Success");
        assertThat(response.getBody().get("traceId")).isNotNull();
        return (Map<String, Object>) response.getBody().get("data");
    }

    private void assertError(
            ResponseEntity<Map> response,
            HttpStatus expectedStatus,
            String expectedCode
    ) {
        assertThat(response.getStatusCode()).isEqualTo(expectedStatus);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody())
                .containsEntry("code", expectedCode);
        assertThat(response.getBody().get("traceId")).isNotNull();
    }

    private long number(Map<?, ?> source, String key) {
        return ((Number) source.get(key)).longValue();
    }
}
