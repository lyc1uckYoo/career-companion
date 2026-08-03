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

import java.net.URI;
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
class AdminPublicJobMySqlIT {

    private static final String PASSWORD = "LocalAdminJob123!";
    private static final long COMPANY_ID = 98101L;
    private static final long PENDING_COMPANY_ID = 98102L;
    private static final long DISABLED_COMPANY_ID = 98103L;
    private static final long APPROVE_JOB_ID = 98201L;
    private static final long REJECT_JOB_ID = 98202L;
    private static final long CONCURRENT_JOB_ID = 98203L;
    private static final long ROLLBACK_JOB_ID = 98204L;
    private static final long EXPIRED_REVIEW_JOB_ID = 98205L;
    private static final long PERCENT_JOB_ID = 98206L;
    private static final long SECOND_QUEUE_JOB_ID = 98207L;
    private static final long VISIBLE_JOB_ID = 98210L;
    private static final long VISIBLE_INTERNSHIP_JOB_ID = 98211L;
    private static final long EXPIRED_PUBLIC_JOB_ID = 98212L;
    private static final long DRAFT_PUBLIC_JOB_ID = 98213L;
    private static final long COMPANY_HIDDEN_JOB_ID = 98214L;
    private static final long ACCOUNT_HIDDEN_JOB_ID = 98215L;
    private static final long NEGOTIABLE_JOB_ID = 98216L;
    private static final long HIGH_SALARY_JOB_ID = 98217L;
    private static final long COMPANY_CONFLICT_JOB_ID = 98218L;
    private static final long ACCOUNT_CONFLICT_JOB_ID = 98219L;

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
                    (98001, 'admin-public-job-user', ?, 'BCRYPT', 'Applicant', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (98002, 'admin-public-job-admin', ?, 'BCRYPT', 'Admin',
                     'ADMIN', 'ACTIVE'),
                    (98003, 'admin-public-job-super', ?, 'BCRYPT', 'Super Admin',
                     'SUPER_ADMIN', 'ACTIVE')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status, submitted_at)
                VALUES
                    (98101, 'Approved Search Company', 'Internet', 'Hangzhou', 3,
                     'APPROVED', '2026-01-01 00:00:00.000'),
                    (98102, 'Pending Search Company', 'Internet', 'Hangzhou', 3,
                     'PENDING_REVIEW', '2026-01-01 00:00:00.000'),
                    (98103, 'Disabled Search Company', 'Internet', 'Hangzhou', 3,
                     'APPROVED', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (98011, 'admin-public-job-enterprise', ?, 'BCRYPT', 98101, 'ACTIVE'),
                    (98012, 'admin-public-job-pending', ?, 'BCRYPT', 98102,
                     'PENDING_REVIEW'),
                    (98013, 'admin-public-job-disabled', ?, 'BCRYPT', 98103, 'DISABLED')
                """, bcrypt, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO job_position (
                    id, company_id, title, employment_type, city,
                    salary_min, salary_max, salary_description,
                    experience_level, education_level, major_requirement,
                    description, requirements, responsibilities, urgent,
                    lifecycle_status, version, content_version,
                    submitted_content_version, approved_content_version,
                    submitted_at, published_at, offline_at, expires_at,
                    updated_at
                ) VALUES
                    (98201, 98101, 'Approval Backend Job', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-02-01 00:00:00.000', NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-02-01 00:00:00.000'),
                    (98202, 98101, 'Reject Backend Job', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-02-02 00:00:00.000', NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-02-02 00:00:00.000'),
                    (98203, 98101, 'Concurrent Review Job', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-02-03 00:00:00.000', NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-02-03 00:00:00.000'),
                    (98204, 98101, 'Rollback Review Job', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-02-04 00:00:00.000', NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-02-04 00:00:00.000'),
                    (98205, 98101, 'Expired Review Job', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-02-05 00:00:00.000', NULL, NULL,
                     DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-02-05 00:00:00.000'),
                    (98206, 98101, '100% Platform Engineer', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-01-01 00:00:00.000', NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-01 00:00:00.000'),
                    (98207, 98101, 'Second Queue Engineer', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-01-02 00:00:00.000', NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-02 00:00:00.000'),
                    (98210, 98101, 'Java Cloud Engineer', 'FULL_TIME', 'Hangzhou',
                     20000, 30000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Develop Java cloud recruitment services.',
                     'Know Java Spring Boot and cloud systems.',
                     'Own backend design and reliable delivery.', TRUE,
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-03 00:00:00.000', '2026-01-05 00:00:00.000', NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-05 00:00:00.000'),
                    (98211, 98101, 'Java Intern', 'INTERNSHIP', 'Shanghai',
                     8000, 12000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Software Engineering', 'Develop Java recruitment services.',
                     'Know Java MySQL and basic testing.',
                     'Implement features with senior engineers.', FALSE,
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-03 00:00:00.000', '2026-01-04 00:00:00.000', NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-04 00:00:00.000'),
                    (98212, 98101, 'Expired Public Job', 'FULL_TIME', 'Hangzhou',
                     20000, 30000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Develop expired backend services.',
                     'Know Java Spring Boot and cloud systems.',
                     'Own backend design and reliable delivery.', FALSE,
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-03 00:00:00.000', '2026-01-03 00:00:00.000', NULL,
                     DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-03 00:00:00.000'),
                    (98213, 98101, 'Draft Public Job', 'FULL_TIME', 'Hangzhou',
                     20000, 30000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Develop draft backend services.',
                     'Know Java Spring Boot and cloud systems.',
                     'Own backend design and reliable delivery.', FALSE,
                     'DRAFT', 0, 0, NULL, NULL,
                     NULL, NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-03 00:00:00.000'),
                    (98214, 98102, 'Company Hidden Job', 'FULL_TIME', 'Hangzhou',
                     20000, 30000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Develop hidden backend services.',
                     'Know Java Spring Boot and cloud systems.',
                     'Own backend design and reliable delivery.', FALSE,
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-03 00:00:00.000', '2026-01-03 00:00:00.000', NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-03 00:00:00.000'),
                    (98215, 98103, 'Account Hidden Job', 'FULL_TIME', 'Hangzhou',
                     20000, 30000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Develop hidden backend services.',
                     'Know Java Spring Boot and cloud systems.',
                     'Own backend design and reliable delivery.', FALSE,
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-03 00:00:00.000', '2026-01-03 00:00:00.000', NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-03 00:00:00.000'),
                    (98216, 98101, 'Negotiable Go Engineer', 'FULL_TIME', 'Hangzhou',
                     NULL, NULL, 'Negotiable', 'ONE_TO_THREE_YEARS', 'MASTER',
                     'Computer Science', 'Develop Go recruitment services.',
                     'Know Go distributed systems and testing.',
                     'Own backend design and reliable delivery.', FALSE,
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-03 00:00:00.000', '2026-01-07 00:00:00.000', NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-07 00:00:00.000'),
                    (98217, 98101, 'Principal Platform Engineer', 'FULL_TIME',
                     'Hangzhou', 30000, 40000, NULL, 'FIVE_PLUS_YEARS', 'MASTER',
                     'Computer Science', 'Lead platform recruitment services.',
                     'Know architecture reliability and mentoring.',
                     'Lead system design and reliable delivery.', FALSE,
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-03 00:00:00.000', '2026-01-06 00:00:00.000', NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-01-06 00:00:00.000'),
                    (98218, 98102, 'Company Conflict Job', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-03-01 00:00:00.000', NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-03-01 00:00:00.000'),
                    (98219, 98103, 'Account Conflict Job', 'FULL_TIME', 'Hangzhou',
                     15000, 25000, NULL, 'FRESH_GRADUATE', 'BACHELOR',
                     'Computer Science', 'Build reliable backend services.',
                     'Know Java and Spring Boot frameworks.',
                     'Develop and review production code.', FALSE,
                     'PENDING_REVIEW', 1, 0, 0, NULL,
                     '2026-03-02 00:00:00.000', NULL, NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY),
                     '2026-03-02 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO job_position_tag
                    (job_id, normalized_value, display_value, sort_order)
                VALUES
                    (98201, 'java', 'Java', 0),
                    (98202, 'java', 'Java', 0),
                    (98203, 'java', 'Java', 0),
                    (98204, 'java', 'Java', 0),
                    (98205, 'java', 'Java', 0),
                    (98210, 'java', 'Java', 0),
                    (98210, 'spring boot', 'Spring Boot', 1),
                    (98211, 'java', 'Java', 0),
                    (98211, 'mysql', 'MySQL', 1),
                    (98216, 'go', 'Go', 0),
                    (98217, 'platform', 'Platform', 0)
                """);
    }

    @Test
    @SuppressWarnings("unchecked")
    void enforcesAdminRbacAndReturnsStableReviewQueueAndDetail() {
        assertError(
                exchange(
                        "/api/admin/job-reviews",
                        HttpMethod.GET,
                        null,
                        null
                ),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );
        assertError(
                exchange(
                        "/api/admin/job-reviews",
                        HttpMethod.GET,
                        login("USER", "admin-public-job-user"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/admin/job-reviews",
                        HttpMethod.GET,
                        login("ENTERPRISE", "admin-public-job-enterprise"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );

        String admin = login("ADMIN", "admin-public-job-admin");
        ResponseEntity<Map> queue = exchange(
                "/api/admin/job-reviews?page=1&size=2",
                HttpMethod.GET,
                admin,
                null
        );
        assertThat(queue.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> items =
                (List<Map<String, Object>>) data(queue).get("items");
        assertThat(items).extracting(item ->
                ((Number) item.get("jobId")).longValue()
        ).containsExactly(PERCENT_JOB_ID, SECOND_QUEUE_JOB_ID);

        ResponseEntity<Map> escaped = exchange(
                "/api/admin/job-reviews?keyword=%25&status=PENDING_REVIEW",
                HttpMethod.GET,
                admin,
                null
        );
        assertThat(((Number) data(escaped).get("total")).longValue()).isOne();
        assertThat((List<Map<String, Object>>) data(escaped).get("items"))
                .singleElement()
                .satisfies(item -> assertThat(
                        ((Number) item.get("jobId")).longValue()
                ).isEqualTo(PERCENT_JOB_ID));

        ResponseEntity<Map> detail = exchange(
                "/api/admin/job-reviews/" + VISIBLE_JOB_ID,
                HttpMethod.GET,
                admin,
                null
        );
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(detail))
                .containsEntry("companyId", (int) COMPANY_ID)
                .containsEntry("companyReviewStatus", "APPROVED")
                .containsEntry("accountStatus", "ACTIVE")
                .containsEntry("status", "PUBLISHED");
        assertThat((List<String>) data(detail).get("tags"))
                .containsExactly("Java", "Spring Boot");

        assertThat(exchange(
                "/api/admin/job-reviews",
                HttpMethod.GET,
                login("ADMIN", "admin-public-job-super"),
                null
        ).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertError(
                exchange(
                        "/api/admin/job-reviews/not-a-number",
                        HttpMethod.GET,
                        admin,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED"
        );
        Map<String, Object> unknownDecision = decision("APPROVE", null, 1, 0);
        unknownDecision.put("companyId", COMPANY_ID);
        assertError(
                exchange(
                        "/api/admin/job-reviews/" + APPROVE_JOB_ID + "/decisions",
                        HttpMethod.POST,
                        admin,
                        unknownDecision
                ),
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED"
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void approvesRejectsAndProtectsVersionExpirationAndQualification() {
        String admin = login("ADMIN", "admin-public-job-admin");
        ResponseEntity<Map> approved = exchange(
                "/api/admin/job-reviews/" + APPROVE_JOB_ID + "/decisions",
                HttpMethod.POST,
                admin,
                decision("APPROVE", null, 1, 0)
        );
        assertThat(approved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(approved))
                .containsEntry("status", "PUBLISHED")
                .containsEntry("version", 2)
                .containsEntry("approvedContentVersion", 0);
        List<Map<String, Object>> approvedEvents =
                (List<Map<String, Object>>) data(approved).get("events");
        assertThat(approvedEvents).singleElement().satisfies(event -> {
            assertThat(event)
                    .containsEntry("eventType", "APPROVE")
                    .containsEntry("operatorPrincipalType", "ADMIN")
                    .containsEntry("operatorPrincipalId", 98002);
            assertThat(event.get("traceId")).isNotNull();
        });
        assertThat(exchange(
                "/api/jobs/" + APPROVE_JOB_ID,
                HttpMethod.GET,
                null,
                null
        ).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> rejected = exchange(
                "/api/admin/job-reviews/" + REJECT_JOB_ID + "/decisions",
                HttpMethod.POST,
                admin,
                decision("REJECT", "Responsibilities need more detail", 1, 0)
        );
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(rejected))
                .containsEntry("status", "REJECTED")
                .containsEntry("version", 2);
        assertThat((List<Map<String, Object>>) data(rejected).get("events"))
                .singleElement()
                .satisfies(event -> assertThat(event)
                        .containsEntry("eventType", "REJECT")
                        .containsEntry(
                                "reason",
                                "Responsibilities need more detail"
                        ));

        assertError(
                exchange(
                        "/api/admin/job-reviews/" + EXPIRED_REVIEW_JOB_ID
                                + "/decisions",
                        HttpMethod.POST,
                        admin,
                        decision("APPROVE", null, 1, 0)
                ),
                HttpStatus.CONFLICT,
                "JOB_REVIEW_EXPIRATION_CONFLICT"
        );
        assertError(
                exchange(
                        "/api/admin/job-reviews/" + PERCENT_JOB_ID + "/decisions",
                        HttpMethod.POST,
                        admin,
                        decision("APPROVE", null, 0, 0)
                ),
                HttpStatus.CONFLICT,
                "JOB_VERSION_CONFLICT"
        );
        assertError(
                exchange(
                        "/api/admin/job-reviews/" + SECOND_QUEUE_JOB_ID
                                + "/decisions",
                        HttpMethod.POST,
                        admin,
                        decision("APPROVE", null, 1, 1)
                ),
                HttpStatus.CONFLICT,
                "JOB_REVIEW_VERSION_CONFLICT"
        );
        assertError(
                exchange(
                        "/api/admin/job-reviews/" + COMPANY_CONFLICT_JOB_ID
                                + "/decisions",
                        HttpMethod.POST,
                        admin,
                        decision("REJECT", "Company is not approved", 1, 0)
                ),
                HttpStatus.CONFLICT,
                "JOB_COMPANY_NOT_APPROVED"
        );
        assertError(
                exchange(
                        "/api/admin/job-reviews/" + ACCOUNT_CONFLICT_JOB_ID
                                + "/decisions",
                        HttpMethod.POST,
                        admin,
                        decision("REJECT", "Account is not active", 1, 0)
                ),
                HttpStatus.CONFLICT,
                "JOB_ENTERPRISE_ACCOUNT_INACTIVE"
        );
    }

    @Test
    void permitsOnlyOneConcurrentAdminDecision() throws Exception {
        String admin = login("ADMIN", "admin-public-job-admin");
        String superAdmin = login("ADMIN", "admin-public-job-super");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> exchange(
                            "/api/admin/job-reviews/" + CONCURRENT_JOB_ID
                                    + "/decisions",
                            HttpMethod.POST,
                            admin,
                            decision("APPROVE", null, 1, 0)
                    ),
                    () -> exchange(
                            "/api/admin/job-reviews/" + CONCURRENT_JOB_ID
                                    + "/decisions",
                            HttpMethod.POST,
                            superAdmin,
                            decision("REJECT", "Concurrent rejection", 1, 0)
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
            ResponseEntity<Map> conflict = responses.stream()
                    .filter(response ->
                            response.getStatusCode() == HttpStatus.CONFLICT
                    )
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.getBody().get("code"))
                    .isIn("JOB_VERSION_CONFLICT", "JOB_STATE_CONFLICT");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT version FROM job_position WHERE id = ?",
                    Integer.class,
                    CONCURRENT_JOB_ID
            )).isEqualTo(2);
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
    void rollsBackAdminDecisionWhenEventInsertFails() {
        String admin = login("ADMIN", "admin-public-job-admin");
        jdbcTemplate.execute("""
                CREATE TRIGGER trg_job_event_record_task0020_fail
                BEFORE INSERT ON job_event_record
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'task0020 forced event failure'
                """);
        try {
            ResponseEntity<Map> failed = exchange(
                    "/api/admin/job-reviews/" + ROLLBACK_JOB_ID + "/decisions",
                    HttpMethod.POST,
                    admin,
                    decision("REJECT", "Rollback this decision", 1, 0)
            );
            assertThat(failed.getStatusCode())
                    .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(jdbcTemplate.queryForMap(
                    """
                    SELECT lifecycle_status, version, approved_content_version
                    FROM job_position
                    WHERE id = ?
                    """,
                    ROLLBACK_JOB_ID
            )).containsEntry("lifecycle_status", "PENDING_REVIEW")
                    .containsEntry("version", 1L);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM job_event_record WHERE job_id = ?",
                    Integer.class,
                    ROLLBACK_JOB_ID
            )).isZero();
        } finally {
            jdbcTemplate.execute(
                    "DROP TRIGGER IF EXISTS trg_job_event_record_task0020_fail"
            );
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void filtersOnlyVisibleJobsWithStableOrderingAndNoReadSideEffects() {
        ResponseEntity<Map> filtered = exchange(
                "/api/jobs?page=1&size=20&skills=java&skills=spring%20boot"
                        + "&city=Hangzhou&salaryMin=15000&salaryMax=35000"
                        + "&education=BACHELOR&company=Approved"
                        + "&employmentType=FULL_TIME"
                        + "&experience=FRESH_GRADUATE",
                HttpMethod.GET,
                null,
                null
        );
        assertThat(filtered.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> filteredItems =
                (List<Map<String, Object>>) data(filtered).get("items");
        assertThat(filteredItems).extracting(item ->
                ((Number) item.get("jobId")).longValue()
        ).containsExactly(VISIBLE_JOB_ID);
        assertThat(filteredItems.get(0))
                .doesNotContainKeys(
                        "status",
                        "version",
                        "contentVersion",
                        "approvedContentVersion"
                );

        ResponseEntity<Map> salarySorted = exchange(
                "/api/jobs?page=1&size=50&company=Approved&sort=SALARY_DESC",
                HttpMethod.GET,
                null,
                null
        );
        List<Map<String, Object>> salaryItems =
                (List<Map<String, Object>>) data(salarySorted).get("items");
        List<Long> salaryIds = salaryItems.stream().map(item ->
                ((Number) item.get("jobId")).longValue()
        ).toList();
        assertThat(salaryIds.get(0)).isEqualTo(HIGH_SALARY_JOB_ID);
        assertThat(salaryIds.indexOf(NEGOTIABLE_JOB_ID))
                .isGreaterThan(salaryIds.indexOf(VISIBLE_INTERNSHIP_JOB_ID));
        assertThat(salaryIds)
                .doesNotContain(
                        EXPIRED_PUBLIC_JOB_ID,
                        DRAFT_PUBLIC_JOB_ID,
                        COMPANY_HIDDEN_JOB_ID,
                        ACCOUNT_HIDDEN_JOB_ID
                );

        for (long hiddenId : List.of(
                EXPIRED_PUBLIC_JOB_ID,
                DRAFT_PUBLIC_JOB_ID,
                COMPANY_HIDDEN_JOB_ID,
                ACCOUNT_HIDDEN_JOB_ID
        )) {
            assertError(
                    exchange(
                            "/api/jobs/" + hiddenId,
                            HttpMethod.GET,
                            null,
                            null
                    ),
                    HttpStatus.NOT_FOUND,
                    "JOB_NOT_FOUND"
            );
        }

        Map<String, Object> before = jdbcTemplate.queryForMap(
                """
                SELECT lifecycle_status, version, content_version,
                       submitted_at, published_at, expires_at, updated_at
                FROM job_position
                WHERE id = ?
                """,
                VISIBLE_JOB_ID
        );
        int beforeEvents = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_event_record WHERE job_id = ?",
                Integer.class,
                VISIBLE_JOB_ID
        );
        ResponseEntity<Map> detail = exchange(
                "/api/jobs/" + VISIBLE_JOB_ID,
                HttpMethod.GET,
                null,
                null
        );
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(data(detail))
                .containsEntry("jobId", (int) VISIBLE_JOB_ID)
                .containsEntry("companyName", "Approved Search Company");
        assertThat((List<String>) data(detail).get("tags"))
                .containsExactly("Java", "Spring Boot");
        assertThat(data(detail))
                .doesNotContainKeys(
                        "status",
                        "version",
                        "contentVersion",
                        "events"
                );
        exchange(
                "/api/jobs?page=1&size=20&keywords=Java",
                HttpMethod.GET,
                null,
                null
        );
        assertThat(jdbcTemplate.queryForMap(
                """
                SELECT lifecycle_status, version, content_version,
                       submitted_at, published_at, expires_at, updated_at
                FROM job_position
                WHERE id = ?
                """,
                VISIBLE_JOB_ID
        )).isEqualTo(before);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_event_record WHERE job_id = ?",
                Integer.class,
                VISIBLE_JOB_ID
        )).isEqualTo(beforeEvents);

        assertError(
                exchange(
                        "/api/jobs?sort=DROP_TABLE",
                        HttpMethod.GET,
                        null,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED"
        );
        assertError(
                exchange(
                        "/api/jobs?salaryMin=30000&salaryMax=10000",
                        HttpMethod.GET,
                        null,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "JOB_VALIDATION_FAILED"
        );
    }

    private Map<String, Object> decision(
            String value,
            String reason,
            long version,
            long submittedContentVersion
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("decision", value);
        payload.put("reason", reason);
        payload.put("version", version);
        payload.put("submittedContentVersion", submittedContentVersion);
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
                URI.create(restTemplate.getRootUri() + path),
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
        assertThat(response.getBody()).containsEntry("code", expectedCode);
        assertThat(response.getBody().get("traceId")).isNotNull();
    }
}
