package com.careercompanion.enterprise;

import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewDecisionCommand;
import com.careercompanion.recruitment.enterprise.admin.application.AdminEnterpriseReviewService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("identity")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(
        named = "CAREERCOMPANION_RUN_MYSQL_IT",
        matches = "true"
)
class AdminEnterpriseReviewMySqlIT {

    private static final String PASSWORD = "LocalDemo123!";

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private AdminEnterpriseReviewService reviewService;

    @BeforeAll
    void seedReviewFixtures() {
        String bcrypt = passwordEncoder.encode(PASSWORD);
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname,
                     status)
                VALUES
                    (96411, 'task0015-applicant', ?, 'BCRYPT',
                     'TASK-0015 Applicant', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (96401, 'task0015-admin-one', ?, 'BCRYPT',
                     'TASK-0015 Admin One', 'ADMIN', 'ACTIVE'),
                    (96402, 'task0015-admin-two', ?, 'BCRYPT',
                     'TASK-0015 Admin Two', 'ADMIN', 'ACTIVE')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status,
                     profile_version, submitted_at, updated_at)
                VALUES
                    (97001, 'TASK0015-LIST-Alpha', 'Internet', 'Shanghai', 3,
                     'PENDING_REVIEW', 1, '2026-07-27 12:00:00.000',
                     '2026-07-27 12:00:00.000'),
                    (97002, 'TASK0015-LIST-Beta', 'AI', 'Beijing', 4,
                     'PENDING_REVIEW', 2, '2026-07-27 11:00:00.000',
                     '2026-07-27 11:00:00.000'),
                    (97003, 'TASK0015 Approve', 'Internet', 'Shanghai', 3,
                     'PENDING_REVIEW', 3, '2026-07-27 10:00:00.000',
                     '2026-07-27 10:00:00.000'),
                    (97004, 'TASK0015 Reject', 'Internet', 'Shanghai', 3,
                     'PENDING_REVIEW', 4, '2026-07-27 09:00:00.000',
                     '2026-07-27 09:00:00.000'),
                    (97005, 'TASK0015 Disabled', 'Internet', 'Shanghai', 3,
                     'PENDING_REVIEW', 5, '2026-07-27 08:00:00.000',
                     '2026-07-27 08:00:00.000'),
                    (97006, 'TASK0015 Stale', 'Internet', 'Shanghai', 3,
                     'PENDING_REVIEW', 6, '2026-07-27 07:00:00.000',
                     '2026-07-27 07:00:00.000'),
                    (97007, 'TASK0015 Draft', 'Internet', 'Shanghai', 3,
                     'DRAFT', 0, NULL, '2026-07-27 06:00:00.000'),
                    (97008, 'TASK0015 Concurrent', 'Internet', 'Shanghai', 3,
                     'PENDING_REVIEW', 8, '2026-07-27 05:00:00.000',
                     '2026-07-27 05:00:00.000'),
                    (97009, 'TASK0015 Rollback', 'Internet', 'Shanghai', 3,
                     'PENDING_REVIEW', 9, '2026-07-27 04:00:00.000',
                     '2026-07-27 04:00:00.000'),
                    (97010, 'TASK0015 Validation', 'Internet', 'Shanghai', 3,
                     'PENDING_REVIEW', 10, '2026-07-27 03:00:00.000',
                     '2026-07-27 03:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm,
                     company_id, status)
                VALUES
                    (97101, 'task0015-list-owner', ?, 'BCRYPT', 97001,
                     'PENDING_REVIEW'),
                    (97102, 'task0015-list-second', ?, 'BCRYPT', 97002,
                     'PENDING_REVIEW'),
                    (97103, 'task0015-approve', ?, 'BCRYPT', 97003,
                     'PENDING_REVIEW'),
                    (97104, 'task0015-reject', ?, 'BCRYPT', 97004,
                     'PENDING_REVIEW'),
                    (97105, 'task0015-disabled', ?, 'BCRYPT', 97005,
                     'DISABLED'),
                    (97106, 'task0015-stale', ?, 'BCRYPT', 97006,
                     'PENDING_REVIEW'),
                    (97107, 'task0015-draft', ?, 'BCRYPT', 97007,
                     'PENDING_REVIEW'),
                    (97108, 'task0015-concurrent', ?, 'BCRYPT', 97008,
                     'PENDING_REVIEW'),
                    (97109, 'task0015-rollback', ?, 'BCRYPT', 97009,
                     'PENDING_REVIEW'),
                    (97110, 'task0015-validation', ?, 'BCRYPT', 97010,
                     'PENDING_REVIEW')
                """,
                bcrypt, bcrypt, bcrypt, bcrypt, bcrypt,
                bcrypt, bcrypt, bcrypt, bcrypt, bcrypt
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void listsFiltersPaginatesAndReturnsDetailUnderAdminRbac() {
        String adminToken = login("ADMIN", "task0015-admin-one");

        ResponseEntity<Map> firstPage = exchange(
                "/api/admin/enterprise-reviews"
                        + "?keyword=TASK0015-LIST"
                        + "&reviewStatus=PENDING_REVIEW"
                        + "&accountStatus=PENDING_REVIEW&page=1&size=1",
                HttpMethod.GET,
                adminToken,
                null
        );
        assertThat(firstPage.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(firstPage.getBody())
                .containsEntry("page", 1)
                .containsEntry("size", 1)
                .containsEntry("total", 2);
        List<Map<String, Object>> firstItems =
                (List<Map<String, Object>>) firstPage.getBody().get("items");
        assertThat(firstItems).hasSize(1);
        assertThat(((Number) firstItems.get(0).get("companyId")).longValue())
                .isEqualTo(97001L);
        assertThat(firstItems.get(0))
                .containsEntry("accountId", 97101)
                .containsEntry("username", "task0015-list-owner");

        ResponseEntity<Map> secondPage = exchange(
                "/api/admin/enterprise-reviews"
                        + "?keyword=TASK0015-LIST&page=2&size=1",
                HttpMethod.GET,
                adminToken,
                null
        );
        List<Map<String, Object>> secondItems =
                (List<Map<String, Object>>) secondPage.getBody().get("items");
        assertThat(((Number) secondItems.get(0).get("companyId")).longValue())
                .isEqualTo(97002L);

        ResponseEntity<Map> usernameMatch = exchange(
                "/api/admin/enterprise-reviews?keyword=list-owner",
                HttpMethod.GET,
                adminToken,
                null
        );
        assertThat(usernameMatch.getBody()).containsEntry("total", 1);

        ResponseEntity<Map> empty = exchange(
                "/api/admin/enterprise-reviews?keyword=TASK0015-NOT-FOUND",
                HttpMethod.GET,
                adminToken,
                null
        );
        assertThat(empty.getBody()).containsEntry("total", 0);
        assertThat((List<?>) empty.getBody().get("items")).isEmpty();

        ResponseEntity<Map> detail = exchange(
                "/api/admin/enterprise-reviews/97001",
                HttpMethod.GET,
                adminToken,
                null
        );
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(detail.getBody())
                .containsEntry("name", "TASK0015-LIST-Alpha")
                .containsEntry("reviewStatus", "PENDING_REVIEW")
                .containsEntry("accountStatus", "PENDING_REVIEW");
        assertThat((List<?>) detail.getBody().get("reviewHistory")).isEmpty();

        assertError(
                exchange(
                        "/api/admin/enterprise-reviews/999999",
                        HttpMethod.GET,
                        adminToken,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "ENTERPRISE_COMPANY_NOT_FOUND"
        );
        assertError(
                exchange(
                        "/api/admin/enterprise-reviews",
                        HttpMethod.GET,
                        null,
                        null
                ),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );
        assertError(
                exchange(
                        "/api/admin/enterprise-reviews",
                        HttpMethod.GET,
                        login("USER", "task0015-applicant"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/admin/enterprise-reviews",
                        HttpMethod.GET,
                        login("ENTERPRISE", "task0015-list-owner"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        "/api/admin/enterprise-reviews?page=0",
                        HttpMethod.GET,
                        adminToken,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
        assertError(
                exchange(
                        "/api/admin/enterprise-reviews?size=101",
                        HttpMethod.GET,
                        adminToken,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
        assertError(
                exchange(
                        "/api/admin/enterprise-reviews?reviewStatus=UNKNOWN",
                        HttpMethod.GET,
                        adminToken,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void approvesAndPersistsAnImmutableReviewFact() {
        String adminToken = login("ADMIN", "task0015-admin-one");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("decision", "APPROVE");
        payload.put("reason", "   ");
        payload.put("profileVersion", 3);

        ResponseEntity<Map> approved = decide(97003, adminToken, payload);

        assertThat(approved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(approved.getBody())
                .containsEntry("reviewStatus", "APPROVED")
                .containsEntry("accountStatus", "ACTIVE");
        assertThat(stringValue(
                "SELECT review_status FROM company WHERE id = 97003"
        )).isEqualTo("APPROVED");
        assertThat(stringValue(
                "SELECT status FROM enterprise_account WHERE id = 97103"
        )).isEqualTo("ACTIVE");

        Map<String, Object> record = jdbcTemplate.queryForMap("""
                SELECT before_status, after_status, decision, reason,
                       reviewer_principal_type, reviewer_principal_id,
                       trace_id
                FROM enterprise_review_record
                WHERE company_id = 97003
                """);
        assertThat(record)
                .containsEntry("before_status", "PENDING_REVIEW")
                .containsEntry("after_status", "APPROVED")
                .containsEntry("decision", "APPROVE")
                .containsEntry("reviewer_principal_type", "ADMIN");
        assertThat(record.get("reason")).isNull();
        assertThat(((Number) record.get("reviewer_principal_id")).longValue())
                .isEqualTo(96401L);
        assertThat((String) record.get("trace_id")).isNotBlank().hasSize(36);

        List<Map<String, Object>> history =
                (List<Map<String, Object>>) approved.getBody()
                        .get("reviewHistory");
        assertThat(history).hasSize(1);
        assertThat(history.get(0))
                .containsEntry("decision", "APPROVE")
                .containsEntry("submittedProfileVersion", 3);

        assertError(
                decide(97003, adminToken, payload),
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );
        assertThat(reviewRecordCount(97003)).isOne();
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectsWithNormalizedReasonAndKeepsAccountPending() {
        String adminToken = login("ADMIN", "task0015-admin-one");

        ResponseEntity<Map> rejected = decide(
                97004,
                adminToken,
                Map.of(
                        "decision", "REJECT",
                        "reason", "  请补充核心业务说明  ",
                        "profileVersion", 4
                )
        );

        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rejected.getBody())
                .containsEntry("reviewStatus", "REJECTED")
                .containsEntry("accountStatus", "PENDING_REVIEW");
        assertThat(stringValue(
                "SELECT status FROM enterprise_account WHERE id = 97104"
        )).isEqualTo("PENDING_REVIEW");
        assertThat(stringValue("""
                SELECT reason FROM enterprise_review_record
                WHERE company_id = 97004
                """)).isEqualTo("请补充核心业务说明");
        List<Map<String, Object>> history =
                (List<Map<String, Object>>) rejected.getBody()
                        .get("reviewHistory");
        assertThat(history).hasSize(1);
        assertThat(history.get(0))
                .containsEntry("decision", "REJECT")
                .containsEntry("reason", "请补充核心业务说明");
    }

    @Test
    void rejectsInvalidConflictingAndDisabledDecisionsWithoutPartialWrites() {
        String adminToken = login("ADMIN", "task0015-admin-one");

        assertError(
                decide(
                        97010,
                        adminToken,
                        Map.of("decision", "UNKNOWN", "profileVersion", 10)
                ),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_REVIEW_DECISION_INVALID"
        );
        assertError(
                decide(
                        97010,
                        adminToken,
                        Map.of(
                                "decision", "REJECT",
                                "reason", " ",
                                "profileVersion", 10
                        )
                ),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_REVIEW_REASON_REQUIRED"
        );
        assertError(
                rawDecision(
                        97010,
                        adminToken,
                        """
                                {
                                  "decision": "APPROVE",
                                  "profileVersion": 10,
                                  "companyId": 97001
                                }
                                """
                ),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
        assertError(
                rawDecision(97010, adminToken, "null"),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
        assertError(
                decide(
                        97006,
                        adminToken,
                        Map.of("decision", "APPROVE", "profileVersion", 5)
                ),
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_VERSION_CONFLICT"
        );
        assertError(
                decide(
                        97007,
                        adminToken,
                        Map.of("decision", "APPROVE", "profileVersion", 0)
                ),
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_STATE_CONFLICT"
        );
        assertError(
                decide(
                        97005,
                        adminToken,
                        Map.of("decision", "APPROVE", "profileVersion", 5)
                ),
                HttpStatus.CONFLICT,
                "ENTERPRISE_ACCOUNT_DISABLED"
        );
        assertError(
                decide(
                        999999,
                        adminToken,
                        Map.of("decision", "APPROVE", "profileVersion", 0)
                ),
                HttpStatus.NOT_FOUND,
                "ENTERPRISE_COMPANY_NOT_FOUND"
        );

        assertPendingWithoutReview(97005, 97105, "DISABLED");
        assertPendingWithoutReview(97006, 97106, "PENDING_REVIEW");
        assertThat(stringValue(
                "SELECT review_status FROM company WHERE id = 97007"
        )).isEqualTo("DRAFT");
        assertThat(reviewRecordCount(97007)).isZero();
        assertPendingWithoutReview(97010, 97110, "PENDING_REVIEW");
    }

    @Test
    void permitsOnlyOneConcurrentDecision() throws Exception {
        String firstAdmin = login("ADMIN", "task0015-admin-one");
        String secondAdmin = login("ADMIN", "task0015-admin-two");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> decide(
                            97008,
                            firstAdmin,
                            Map.of(
                                    "decision", "APPROVE",
                                    "profileVersion", 8
                            )
                    ),
                    () -> decide(
                            97008,
                            secondAdmin,
                            Map.of(
                                    "decision", "REJECT",
                                    "reason", "并发拒绝",
                                    "profileVersion", 8
                            )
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
                    .containsExactlyInAnyOrder(
                            HttpStatus.OK,
                            HttpStatus.CONFLICT
                    );
            ResponseEntity<Map> conflict = responses.stream()
                    .filter(response ->
                            response.getStatusCode() == HttpStatus.CONFLICT)
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.getBody())
                    .containsEntry(
                            "code",
                            "ENTERPRISE_REVIEW_STATE_CONFLICT"
                    );
            assertThat(reviewRecordCount(97008)).isOne();
            String companyStatus = stringValue(
                    "SELECT review_status FROM company WHERE id = 97008"
            );
            String accountStatus = stringValue(
                    "SELECT status FROM enterprise_account WHERE id = 97108"
            );
            if ("APPROVED".equals(companyStatus)) {
                assertThat(accountStatus).isEqualTo("ACTIVE");
            } else {
                assertThat(companyStatus).isEqualTo("REJECTED");
                assertThat(accountStatus).isEqualTo("PENDING_REVIEW");
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rollsBackCompanyAndAccountWhenReviewFactCannotBeWritten() {
        assertThatThrownBy(() -> reviewService.decide(
                999999L,
                97009L,
                AdminEnterpriseReviewDecisionCommand.parse(
                        "APPROVE",
                        null,
                        9L
                ),
                "task-0015-reviewer-fk-rollback"
        )).isInstanceOf(DataIntegrityViolationException.class);

        assertPendingWithoutReview(97009, 97109, "PENDING_REVIEW");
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
        assertThat(response.getBody()).isNotNull();
        return (String) response.getBody().get("accessToken");
    }

    private ResponseEntity<Map> decide(
            long companyId,
            String token,
            Map<String, Object> payload
    ) {
        return exchange(
                "/api/admin/enterprise-reviews/"
                        + companyId
                        + "/decisions",
                HttpMethod.POST,
                token,
                payload
        );
    }

    private ResponseEntity<Map> rawDecision(
            long companyId,
            String token,
            String payload
    ) {
        HttpHeaders headers = headers(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(
                "/api/admin/enterprise-reviews/"
                        + companyId
                        + "/decisions",
                HttpMethod.POST,
                new HttpEntity<>(payload, headers),
                Map.class
        );
    }

    private ResponseEntity<Map> exchange(
            String path,
            HttpMethod method,
            String token,
            Object payload
    ) {
        return restTemplate.exchange(
                path,
                method,
                new HttpEntity<>(payload, headers(token)),
                Map.class
        );
    }

    private HttpHeaders headers(String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return headers;
    }

    private String stringValue(String sql) {
        return jdbcTemplate.queryForObject(sql, String.class);
    }

    private int reviewRecordCount(long companyId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM enterprise_review_record "
                        + "WHERE company_id = ?",
                Integer.class,
                companyId
        );
    }

    private void assertPendingWithoutReview(
            long companyId,
            long accountId,
            String accountStatus
    ) {
        assertThat(stringValue(
                "SELECT review_status FROM company WHERE id = " + companyId
        )).isEqualTo("PENDING_REVIEW");
        assertThat(stringValue(
                "SELECT status FROM enterprise_account WHERE id = " + accountId
        )).isEqualTo(accountStatus);
        assertThat(reviewRecordCount(companyId)).isZero();
    }

    private void assertError(
            ResponseEntity<Map> response,
            HttpStatus expectedStatus,
            String expectedCode
    ) {
        assertThat(response.getStatusCode()).isEqualTo(expectedStatus);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("code")).isEqualTo(expectedCode);
        assertThat(response.getBody().get("traceId")).isNotNull();
    }
}
