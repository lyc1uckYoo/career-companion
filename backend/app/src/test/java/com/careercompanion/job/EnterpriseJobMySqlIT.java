package com.careercompanion.job;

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
@EnabledIfEnvironmentVariable(named = "CAREERCOMPANION_RUN_MYSQL_IT", matches = "true")
class EnterpriseJobMySqlIT {

    private static final String PASSWORD = "LocalJob123!";
    private static final long COMPANY_ID = 97101L;
    private static final long OTHER_COMPANY_ID = 97102L;
    private static final long PUBLISHED_JOB_ID = 97201L;
    private static final long EXPIRED_JOB_ID = 97202L;
    private static final long CONCURRENT_JOB_ID = 97203L;
    private static final long ROLLBACK_JOB_ID = 97204L;
    private static final long REJECTED_JOB_ID = 97206L;
    private static final String FUTURE = "2027-07-27T12:00:00Z";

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
                    (97001, 'job-it-applicant', ?, 'BCRYPT', 'Applicant', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (97002, 'job-it-admin', ?, 'BCRYPT', 'Admin', 'ADMIN', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status, submitted_at)
                VALUES
                    (97101, 'Enterprise Job Owner', 'Internet', 'Shanghai', 3,
                     'APPROVED', '2026-01-01 00:00:00.000'),
                    (97102, 'Other Job Owner', 'Internet', 'Beijing', 3,
                     'APPROVED', '2026-01-01 00:00:00.000'),
                    (97103, 'Pending Job Owner', 'Internet', 'Hangzhou', 3,
                     'PENDING_REVIEW', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (97011, 'job-it-owner', ?, 'BCRYPT', 97101, 'ACTIVE'),
                    (97012, 'job-it-other', ?, 'BCRYPT', 97102, 'ACTIVE'),
                    (97013, 'job-it-pending', ?, 'BCRYPT', 97103, 'PENDING_REVIEW')
                """, bcrypt, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO job_position (
                    id, company_id, title, employment_type, city,
                    salary_min, salary_max, experience_level, education_level,
                    description, requirements, lifecycle_status, version,
                    content_version, submitted_content_version,
                    approved_content_version, submitted_at, published_at,
                    expires_at
                ) VALUES
                    (97201, 97101, 'Published Backend Engineer', 'FULL_TIME',
                     'Shanghai', 15000, 25000, 'ONE_TO_THREE_YEARS', 'BACHELOR',
                     'Build reliable recruitment backend services.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2027-07-27 12:00:00.000'),
                    (97202, 97101, 'Expired Backend Engineer', 'FULL_TIME',
                     'Shanghai', 15000, 25000, 'ONE_TO_THREE_YEARS', 'BACHELOR',
                     'Build reliable recruitment backend services.',
                     'Know Java Spring Boot and MySQL well.',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000', '2026-01-02 00:00:00.000',
                     '2026-01-03 00:00:00.000'),
                    (97203, 97101, 'Concurrent Draft Job', 'FULL_TIME',
                     'Shanghai', 15000, 25000, 'ONE_TO_THREE_YEARS', 'BACHELOR',
                     'Build reliable recruitment backend services.',
                     'Know Java Spring Boot and MySQL well.',
                     'DRAFT', 0, 0, NULL, NULL, NULL, NULL,
                     '2027-07-27 12:00:00.000'),
                    (97204, 97101, 'Rollback Draft Job', 'FULL_TIME',
                     'Shanghai', 15000, 25000, 'ONE_TO_THREE_YEARS', 'BACHELOR',
                     'Build reliable recruitment backend services.',
                     'Know Java Spring Boot and MySQL well.',
                     'DRAFT', 0, 0, NULL, NULL, NULL, NULL,
                     '2027-07-27 12:00:00.000'),
                    (97205, 97102, 'Other Company Draft Job', 'FULL_TIME',
                     'Beijing', 15000, 25000, 'ONE_TO_THREE_YEARS', 'BACHELOR',
                     'Build reliable recruitment backend services.',
                     'Know Java Spring Boot and MySQL well.',
                     'DRAFT', 0, 0, NULL, NULL, NULL, NULL,
                     '2027-07-27 12:00:00.000'),
                    (97206, 97101, 'Rejected Draft Job', 'FULL_TIME',
                     'Shanghai', 15000, 25000, 'ONE_TO_THREE_YEARS', 'BACHELOR',
                     'Build reliable recruitment backend services.',
                     'Know Java Spring Boot and MySQL well.',
                     'REJECTED', 1, 0, 0, NULL,
                     '2026-01-01 00:00:00.000', NULL,
                     '2027-07-27 20:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO job_position_tag
                    (job_id, normalized_value, display_value, sort_order)
                VALUES
                    (97204, 'java', 'Java', 0)
                """);
        jdbcTemplate.update("""
                INSERT INTO job_event_record (
                    job_id, event_type, before_status, after_status,
                    job_version_before, job_version_after, content_version,
                    reason, operator_principal_type, operator_principal_id,
                    trace_id, occurred_at
                ) VALUES (
                    97206, 'REJECT', 'PENDING_REVIEW', 'REJECTED',
                    0, 1, 0, 'Please add clearer responsibilities',
                    'ADMIN', 97002, 'job-it-seed-rejection',
                    '2026-01-02 00:00:00.000'
                )
                """);
    }

    @Test
    @SuppressWarnings("unchecked")
    void createsListsReadsUpdatesAndSubmitsWithEnvelopeAndOwnership() {
        String token = login("ENTERPRISE", "job-it-owner");
        Map<String, Object> payload =
                contentPayload("  Enterprise Created Job  ", List.of(
                        " Java ",
                        "java",
                        "MySQL"
                ));
        ResponseEntity<Map> created = exchange(
                "/api/enterprise/jobs",
                HttpMethod.POST,
                token,
                payload
        );
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertEnvelope(created);
        Map<String, Object> createdData =
                (Map<String, Object>) created.getBody().get("data");
        long jobId = ((Number) createdData.get("jobId")).longValue();
        assertThat(createdData)
                .containsEntry("companyId", (int) COMPANY_ID)
                .containsEntry("status", "DRAFT")
                .containsEntry("version", 0)
                .containsEntry("contentVersion", 0);
        assertThat((List<String>) createdData.get("tags"))
                .containsExactly("Java", "MySQL");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_event_record WHERE job_id = ?",
                Integer.class,
                jobId
        )).isOne();

        ResponseEntity<Map> list = exchange(
                "/api/enterprise/jobs?page=1&size=20&keyword=Created&status=DRAFT",
                HttpMethod.GET,
                token,
                null
        );
        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertEnvelope(list);
        Map<String, Object> page = (Map<String, Object>) list.getBody().get("data");
        assertThat(((Number) page.get("total")).longValue()).isOne();

        assertError(
                exchange(
                        "/api/enterprise/jobs/97205",
                        HttpMethod.GET,
                        token,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "JOB_NOT_FOUND"
        );

        Map<String, Object> unknown = new LinkedHashMap<>(payload);
        unknown.put("companyId", OTHER_COMPANY_ID);
        assertError(
                exchange(
                        "/api/enterprise/jobs",
                        HttpMethod.POST,
                        token,
                        unknown
                ),
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED"
        );

        Map<String, Object> noOp = new LinkedHashMap<>(payload);
        noOp.put("title", "Enterprise Created Job");
        noOp.put("version", 0);
        ResponseEntity<Map> unchanged = exchange(
                "/api/enterprise/jobs/" + jobId,
                HttpMethod.PUT,
                token,
                noOp
        );
        assertThat(unchanged.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(unchanged)).containsEntry("version", 0);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_event_record WHERE job_id = ?",
                Integer.class,
                jobId
        )).isOne();

        Map<String, Object> changed = new LinkedHashMap<>(noOp);
        changed.put("title", "Enterprise Updated Job");
        changed.put("tags", List.of("Spring"));
        ResponseEntity<Map> updated = exchange(
                "/api/enterprise/jobs/" + jobId,
                HttpMethod.PUT,
                token,
                changed
        );
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(updated))
                .containsEntry("version", 1)
                .containsEntry("contentVersion", 1);

        ResponseEntity<Map> submitted = exchange(
                "/api/enterprise/jobs/" + jobId + "/review-submissions",
                HttpMethod.POST,
                token,
                Map.of("version", 1)
        );
        assertThat(submitted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(submitted))
                .containsEntry("status", "PENDING_REVIEW")
                .containsEntry("version", 2)
                .containsEntry("contentVersion", 1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_event_record WHERE job_id = ?",
                Integer.class,
                jobId
        )).isEqualTo(3);
    }

    @Test
    void enforcesAuthenticationAndRbacBeforeJobUseCases() {
        assertError(
                exchange("/api/enterprise/jobs", HttpMethod.GET, null, null),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );
        assertError(
                exchange(
                        "/api/enterprise/jobs",
                        HttpMethod.GET,
                        login("USER", "job-it-applicant"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/enterprise/jobs",
                        HttpMethod.GET,
                        login("ADMIN", "job-it-admin"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/enterprise/jobs",
                        HttpMethod.GET,
                        login("ENTERPRISE", "job-it-pending"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/enterprise/jobs/not-a-number",
                        HttpMethod.GET,
                        login("ENTERPRISE", "job-it-owner"),
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED"
        );
    }

    @Test
    void offlinesRepublishesAndRenewsOnlyApprovedContent() {
        String token = login("ENTERPRISE", "job-it-owner");
        ResponseEntity<Map> offline = exchange(
                "/api/enterprise/jobs/" + PUBLISHED_JOB_ID + "/offline",
                HttpMethod.POST,
                token,
                Map.of("version", 1, "reason", "Position filled")
        );
        assertThat(offline.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(offline))
                .containsEntry("status", "OFFLINE")
                .containsEntry("version", 2);

        assertError(
                exchange(
                        "/api/enterprise/jobs/" + PUBLISHED_JOB_ID + "/republish",
                        HttpMethod.POST,
                        token,
                        Map.of("version", 2)
                ),
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED"
        );

        Map<String, Object> republish = new LinkedHashMap<>();
        republish.put("version", 2);
        republish.put("expiresAt", FUTURE);
        ResponseEntity<Map> republished = exchange(
                "/api/enterprise/jobs/" + PUBLISHED_JOB_ID + "/republish",
                HttpMethod.POST,
                token,
                republish
        );
        assertThat(republished.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(republished))
                .containsEntry("status", "PUBLISHED")
                .containsEntry("version", 3);

        Map<String, Object> renew = new LinkedHashMap<>();
        renew.put("version", 1);
        renew.put("expiresAt", FUTURE);
        ResponseEntity<Map> renewed = exchange(
                "/api/enterprise/jobs/" + EXPIRED_JOB_ID + "/republish",
                HttpMethod.POST,
                token,
                renew
        );
        assertThat(renewed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(renewed))
                .containsEntry("status", "PUBLISHED")
                .containsEntry("version", 2);
    }

    @Test
    void rejectedJobRequiresAnActualContentChangeBeforeResubmission() {
        String token = login("ENTERPRISE", "job-it-owner");
        assertError(
                exchange(
                        "/api/enterprise/jobs/" + REJECTED_JOB_ID
                                + "/review-submissions",
                        HttpMethod.POST,
                        token,
                        Map.of("version", 1)
                ),
                HttpStatus.CONFLICT,
                "JOB_REVIEW_CHANGE_REQUIRED"
        );

        ResponseEntity<Map> noOp = exchange(
                "/api/enterprise/jobs/" + REJECTED_JOB_ID,
                HttpMethod.PUT,
                token,
                updatePayload(1, "Rejected Draft Job", List.of())
        );
        assertThat(noOp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(noOp))
                .containsEntry("status", "REJECTED")
                .containsEntry("version", 1)
                .containsEntry(
                        "latestRejectionReason",
                        "Please add clearer responsibilities"
                );

        ResponseEntity<Map> changed = exchange(
                "/api/enterprise/jobs/" + REJECTED_JOB_ID,
                HttpMethod.PUT,
                token,
                updatePayload(1, "Rejected Job Updated", List.of("Java"))
        );
        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(changed))
                .containsEntry("status", "DRAFT")
                .containsEntry("version", 2)
                .containsEntry("contentVersion", 1);

        ResponseEntity<Map> submitted = exchange(
                "/api/enterprise/jobs/" + REJECTED_JOB_ID
                        + "/review-submissions",
                HttpMethod.POST,
                token,
                Map.of("version", 2)
        );
        assertThat(submitted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(submitted))
                .containsEntry("status", "PENDING_REVIEW")
                .containsEntry("version", 3);
    }

    @Test
    void permitsOnlyOneConcurrentUpdateForTheSameVersion() throws Exception {
        String token = login("ENTERPRISE", "job-it-owner");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> exchange(
                            "/api/enterprise/jobs/" + CONCURRENT_JOB_ID,
                            HttpMethod.PUT,
                            token,
                            updatePayload(0, "Concurrent Job One", List.of("Java"))
                    ),
                    () -> exchange(
                            "/api/enterprise/jobs/" + CONCURRENT_JOB_ID,
                            HttpMethod.PUT,
                            token,
                            updatePayload(0, "Concurrent Job Two", List.of("MySQL"))
                    )
            );
            List<ResponseEntity<Map>> responses = new ArrayList<>();
            executor.invokeAll(calls).forEach(future -> {
                try {
                    responses.add(future.get());
                } catch (Exception exception) {
                    throw new AssertionError(exception);
                }
            });

            assertThat(responses)
                    .extracting(ResponseEntity::getStatusCode)
                    .containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
            assertThat(responses.stream()
                    .filter(response -> response.getStatusCode() == HttpStatus.CONFLICT)
                    .findFirst()
                    .orElseThrow()
                    .getBody()).containsEntry("code", "JOB_VERSION_CONFLICT");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT version FROM job_position WHERE id = ?",
                    Integer.class,
                    CONCURRENT_JOB_ID
            )).isOne();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM job_event_record WHERE job_id = ?",
                    Integer.class,
                    CONCURRENT_JOB_ID
            )).isOne();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rollsBackJobAndTagsWhenEventInsertFails() {
        String token = login("ENTERPRISE", "job-it-owner");
        jdbcTemplate.execute("""
                CREATE TRIGGER trg_job_event_record_task0019_fail
                BEFORE INSERT ON job_event_record
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'task0019 forced event failure'
                """);
        try {
            ResponseEntity<Map> failed = exchange(
                    "/api/enterprise/jobs/" + ROLLBACK_JOB_ID,
                    HttpMethod.PUT,
                    token,
                    updatePayload(0, "Rollback Must Not Persist", List.of("Spring"))
            );
            assertThat(failed.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT title FROM job_position WHERE id = ?",
                    String.class,
                    ROLLBACK_JOB_ID
            )).isEqualTo("Rollback Draft Job");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT version FROM job_position WHERE id = ?",
                    Integer.class,
                    ROLLBACK_JOB_ID
            )).isZero();
            assertThat(jdbcTemplate.queryForList(
                    """
                    SELECT display_value
                    FROM job_position_tag
                    WHERE job_id = ?
                    ORDER BY sort_order
                    """,
                    String.class,
                    ROLLBACK_JOB_ID
            )).containsExactly("Java");
        } finally {
            jdbcTemplate.execute(
                    "DROP TRIGGER IF EXISTS trg_job_event_record_task0019_fail"
            );
        }
    }

    private Map<String, Object> updatePayload(
            long version,
            String title,
            List<String> tags
    ) {
        Map<String, Object> payload = contentPayload(title, tags);
        payload.put("version", version);
        return payload;
    }

    private Map<String, Object> contentPayload(
            String title,
            List<String> tags
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("employmentType", "FULL_TIME");
        payload.put("city", "Shanghai");
        payload.put("address", null);
        payload.put("salaryMin", 15000);
        payload.put("salaryMax", 25000);
        payload.put("salaryDescription", null);
        payload.put("experienceLevel", "ONE_TO_THREE_YEARS");
        payload.put("educationLevel", "BACHELOR");
        payload.put("majorRequirement", null);
        payload.put("description", "Build reliable recruitment backend services.");
        payload.put("requirements", "Know Java Spring Boot and MySQL well.");
        payload.put("responsibilities", null);
        payload.put("urgent", false);
        payload.put("expiresAt", FUTURE);
        payload.put("tags", tags);
        return payload;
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
        assertEnvelope(response);
        return (Map<String, Object>) response.getBody().get("data");
    }

    private void assertEnvelope(ResponseEntity<Map> response) {
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody())
                .containsEntry("code", "OK")
                .containsEntry("message", "Success");
        assertThat(response.getBody().get("traceId")).isNotNull();
        assertThat(response.getBody().get("data")).isNotNull();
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
}
