package com.careercompanion.enterprise;

import org.junit.jupiter.api.AfterAll;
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
class EnterpriseProfileMySqlIT {

    private static final String PASSWORD = "LocalDemo123!";

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeAll
    void seedAccountsAndCompanies() {
        String bcrypt = passwordEncoder.encode(PASSWORD);
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname, status)
                VALUES
                    (95101, 'enterprise-profile-applicant', ?, 'BCRYPT',
                     'Applicant', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (95201, 'enterprise-profile-admin', ?, 'BCRYPT',
                     'Administrator', 'ADMIN', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status,
                     profile_version, submitted_at)
                VALUES
                    (95001, 'Ownership Enterprise', 'Internet', 'Shanghai', 3,
                     'DRAFT', 0, NULL),
                    (95002, 'Replacement Enterprise', 'Internet', 'Shanghai', 3,
                     'DRAFT', 0, NULL),
                    (95003, 'Submission Enterprise', 'Internet', 'Shanghai', 3,
                     'DRAFT', 0, NULL),
                    (95004, 'Approved Enterprise', 'Internet', 'Shanghai', 3,
                     'APPROVED', 0, CURRENT_TIMESTAMP(3)),
                    (95005, 'Rejected Enterprise', 'Internet', 'Shanghai', 3,
                     'REJECTED', 2, CURRENT_TIMESTAMP(3)),
                    (95006, 'Incomplete Enterprise', NULL, NULL, NULL,
                     'DRAFT', 0, NULL),
                    (95007, 'Concurrent Enterprise', 'Internet', 'Shanghai', 3,
                     'DRAFT', 0, NULL),
                    (95008, 'Concurrent Submission', 'Internet', 'Shanghai', 3,
                     'DRAFT', 0, NULL)
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (94001, 'enterprise-profile-owner', ?, 'BCRYPT', 95001,
                     'PENDING_REVIEW'),
                    (94002, 'enterprise-profile-replace', ?, 'BCRYPT', 95002,
                     'PENDING_REVIEW'),
                    (94003, 'enterprise-profile-submit', ?, 'BCRYPT', 95003,
                     'PENDING_REVIEW'),
                    (94004, 'enterprise-profile-approved', ?, 'BCRYPT', 95004,
                     'ACTIVE'),
                    (94005, 'enterprise-profile-rejected', ?, 'BCRYPT', 95005,
                     'PENDING_REVIEW'),
                    (94006, 'enterprise-profile-incomplete', ?, 'BCRYPT', 95006,
                     'PENDING_REVIEW'),
                    (94007, 'enterprise-profile-race', ?, 'BCRYPT', 95007,
                     'PENDING_REVIEW'),
                    (94008, 'enterprise-submission-race', ?, 'BCRYPT', 95008,
                     'PENDING_REVIEW')
                """, bcrypt, bcrypt, bcrypt, bcrypt, bcrypt, bcrypt, bcrypt, bcrypt);
    }

    @AfterAll
    void clearFixtures() {
        jdbcTemplate.update(
                "DELETE FROM enterprise_account WHERE id BETWEEN 94001 AND 94008"
        );
        jdbcTemplate.update(
                "DELETE FROM company WHERE id BETWEEN 95001 AND 95008"
        );
        jdbcTemplate.update(
                "DELETE FROM admin_account WHERE id = 95201"
        );
        jdbcTemplate.update(
                "DELETE FROM applicant_account WHERE id = 95101"
        );
    }

    @Test
    void readsOnlyTheAuthenticatedEnterpriseCompanyAndEnforcesRbac() {
        ResponseEntity<Map> owner = getProfile(
                login("ENTERPRISE", "enterprise-profile-owner")
        );
        assertThat(owner.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(owner.getBody()).containsEntry("companyId", 95001)
                .containsEntry("name", "Ownership Enterprise")
                .containsEntry("reviewStatus", "DRAFT")
                .containsEntry("version", 0);

        ResponseEntity<Map> otherOwner = getProfile(
                login("ENTERPRISE", "enterprise-profile-replace")
        );
        assertThat(otherOwner.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(otherOwner.getBody()).containsEntry("companyId", 95002);

        assertError(getProfile(null), HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED");
        assertError(
                getProfile(login("USER", "enterprise-profile-applicant")),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                getProfile(login("ADMIN", "enterprise-profile-admin")),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
    }

    @Test
    void fullyReplacesNormalizesAndValidatesProfile() {
        String token = login("ENTERPRISE", "enterprise-profile-replace");
        Map<String, Object> update = profilePayload(
                0,
                "  Normalized Enterprise  "
        );
        update.put("logoUrl", "/api/files/logos/normalized.png");
        update.put("industry", "  Internet  ");
        update.put("city", "  Shanghai  ");
        update.put("address", "  ");
        update.put("websiteUrl", "  https://example.test  ");
        update.put("recruitmentUrl", "");
        update.put("scaleCode", 4);
        update.put("description", "  Profile  ");

        ResponseEntity<Map> changed = putProfile(token, update);
        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(changed.getBody())
                .containsEntry("name", "Normalized Enterprise")
                .containsEntry("industry", "Internet")
                .containsEntry("city", "Shanghai")
                .containsEntry("websiteUrl", "https://example.test")
                .containsEntry("scaleCode", 4)
                .containsEntry("description", "Profile")
                .containsEntry("version", 1);
        assertThat(changed.getBody().get("address")).isNull();
        assertThat(changed.getBody().get("recruitmentUrl")).isNull();

        ResponseEntity<Map> noOp = putProfile(
                token,
                normalizedPayload(1, "Normalized Enterprise")
        );
        assertThat(noOp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(noOp.getBody()).containsEntry("version", 1);

        Map<String, Object> unknown = normalizedPayload(1, "Unknown Field");
        unknown.put("companyId", 95001);
        assertError(
                putProfile(token, unknown),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );

        Map<String, Object> invalidUrl = normalizedPayload(1, "Invalid URL");
        invalidUrl.put("websiteUrl", "ftp://example.test");
        assertError(
                putProfile(token, invalidUrl),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );

        Map<String, Object> externalLogo = normalizedPayload(1, "External Logo");
        externalLogo.put("logoUrl", "https://untrusted.example.test/logo.png");
        assertError(
                putProfile(token, externalLogo),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );

        assertError(
                putProfile(token, normalizedPayload(0, "Stale Update")),
                HttpStatus.CONFLICT,
                "ENTERPRISE_PROFILE_VERSION_CONFLICT"
        );
        assertThat(jdbcTemplate.queryForObject(
                "SELECT profile_version FROM company WHERE id = 95002",
                Integer.class
        )).isOne();
    }

    @Test
    void submitsCompleteDraftAndMakesPendingProfileReadOnly() {
        String token = login("ENTERPRISE", "enterprise-profile-submit");

        ResponseEntity<Map> submitted = submit(token, Map.of("version", 0));
        assertThat(submitted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(submitted.getBody())
                .containsEntry("reviewStatus", "PENDING_REVIEW")
                .containsEntry("version", 0);
        assertThat(submitted.getBody().get("submittedAt")).isNotNull();

        assertError(
                submit(token, Map.of("version", 0)),
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_IN_PROGRESS"
        );
        assertError(
                putProfile(token, unchangedSubmissionPayload()),
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_IN_PROGRESS"
        );
        assertError(
                putProfile(token, profilePayload(0, "Pending Update")),
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_IN_PROGRESS"
        );

        Map<String, Object> invalidSubmission = new LinkedHashMap<>();
        invalidSubmission.put("version", 0);
        invalidSubmission.put("companyId", 95003);
        assertError(
                submit(token, invalidSubmission),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_PROFILE_VALIDATION_FAILED"
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void approvedChangeReturnsCompanyToDraftAndRevokesJobPermission() {
        String token = login("ENTERPRISE", "enterprise-profile-approved");
        assertThat(permissions(token))
                .contains("ENTERPRISE_JOB_MANAGE", "ENTERPRISE_PROFILE_MANAGE");

        ResponseEntity<Map> changed = putProfile(
                token,
                profilePayload(0, "Approved Enterprise Changed")
        );
        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(changed.getBody())
                .containsEntry("reviewStatus", "DRAFT")
                .containsEntry("version", 1);
        assertThat(changed.getBody().get("submittedAt")).isNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM enterprise_account WHERE id = 94004",
                String.class
        )).isEqualTo("PENDING_REVIEW");
        assertThat(permissions(token))
                .contains("ENTERPRISE_PROFILE_MANAGE")
                .doesNotContain("ENTERPRISE_JOB_MANAGE");
    }

    @Test
    void rejectsIncompleteAndUnchangedRejectedSubmissions() {
        assertError(
                submit(
                        login("ENTERPRISE", "enterprise-profile-incomplete"),
                        Map.of("version", 0)
                ),
                HttpStatus.BAD_REQUEST,
                "ENTERPRISE_REVIEW_PROFILE_INCOMPLETE"
        );
        assertError(
                submit(
                        login("ENTERPRISE", "enterprise-profile-rejected"),
                        Map.of("version", 2)
                ),
                HttpStatus.CONFLICT,
                "ENTERPRISE_REVIEW_CHANGE_REQUIRED"
        );
    }

    @Test
    void permitsOnlyOneConcurrentWriteForTheSameVersion() throws Exception {
        String token = login("ENTERPRISE", "enterprise-profile-race");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> putProfile(
                            token,
                            profilePayload(0, "Concurrent Enterprise One")
                    ),
                    () -> putProfile(
                            token,
                            profilePayload(0, "Concurrent Enterprise Two")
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
                    .filter(response -> response.getStatusCode() == HttpStatus.CONFLICT)
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.getBody())
                    .containsEntry("code", "ENTERPRISE_PROFILE_VERSION_CONFLICT");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT profile_version FROM company WHERE id = 95007",
                    Integer.class
            )).isOne();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void permitsOnlyOneConcurrentSubmissionForTheSameVersion() throws Exception {
        String token = login("ENTERPRISE", "enterprise-submission-race");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> submit(token, Map.of("version", 0)),
                    () -> submit(token, Map.of("version", 0))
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
                    .filter(response -> response.getStatusCode() == HttpStatus.CONFLICT)
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.getBody())
                    .containsEntry("code", "ENTERPRISE_REVIEW_IN_PROGRESS");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT profile_version FROM company WHERE id = 95008",
                    Integer.class
            )).isZero();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT review_status FROM company WHERE id = 95008",
                    String.class
            )).isEqualTo("PENDING_REVIEW");
        } finally {
            executor.shutdownNow();
        }
    }

    private Map<String, Object> profilePayload(long version, String name) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", name);
        payload.put("logoUrl", null);
        payload.put("industry", "Internet");
        payload.put("city", "Shanghai");
        payload.put("address", null);
        payload.put("websiteUrl", "https://example.test");
        payload.put("recruitmentUrl", null);
        payload.put("scaleCode", 3);
        payload.put("description", "Enterprise profile");
        payload.put("version", version);
        return payload;
    }

    private Map<String, Object> unchangedSubmissionPayload() {
        Map<String, Object> payload = profilePayload(0, "Submission Enterprise");
        payload.put("websiteUrl", null);
        payload.put("description", null);
        return payload;
    }

    private Map<String, Object> normalizedPayload(long version, String name) {
        Map<String, Object> payload = profilePayload(version, name);
        payload.put("logoUrl", "/api/files/logos/normalized.png");
        payload.put("scaleCode", 4);
        payload.put("description", "Profile");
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
        assertThat(response.getBody()).isNotNull();
        return (String) response.getBody().get("accessToken");
    }

    @SuppressWarnings("unchecked")
    private List<String> permissions(String token) {
        ResponseEntity<Map> response = exchange(
                "/api/auth/permissions",
                HttpMethod.GET,
                token,
                null
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return (List<String>) response.getBody().get("permissions");
    }

    private ResponseEntity<Map> getProfile(String token) {
        return exchange(
                "/api/enterprise/profile",
                HttpMethod.GET,
                token,
                null
        );
    }

    private ResponseEntity<Map> putProfile(
            String token,
            Map<String, Object> payload
    ) {
        return exchange(
                "/api/enterprise/profile",
                HttpMethod.PUT,
                token,
                payload
        );
    }

    private ResponseEntity<Map> submit(
            String token,
            Map<String, Object> payload
    ) {
        return exchange(
                "/api/enterprise/profile/review-submissions",
                HttpMethod.POST,
                token,
                payload
        );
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
