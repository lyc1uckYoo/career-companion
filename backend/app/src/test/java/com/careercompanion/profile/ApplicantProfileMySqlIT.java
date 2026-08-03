package com.careercompanion.profile;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
@EnabledIfEnvironmentVariable(named = "CAREERCOMPANION_RUN_MYSQL_IT", matches = "true")
class ApplicantProfileMySqlIT {

    private static final String PASSWORD = "LocalDemo123!";

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void seedAccounts() {
        clearAccounts();
        String bcrypt = passwordEncoder.encode(PASSWORD);
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname,
                     phone, email, status)
                VALUES
                    (1101, 'applicant-alpha', ?, 'BCRYPT', 'Alpha',
                     NULL, NULL, 'ACTIVE'),
                    (1102, 'applicant-beta', ?, 'BCRYPT', 'Beta',
                     '+8613900000002', 'beta@example.test', 'ACTIVE'),
                    (1103, 'applicant-race', ?, 'BCRYPT', 'Race',
                     NULL, NULL, 'ACTIVE')
                """, bcrypt, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status, submitted_at)
                VALUES
                    (22201, '资料测试已审核企业', '互联网', '上海', 3,
                     'APPROVED', CURRENT_TIMESTAMP(3))
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (2201, 'enterprise-profile-test', ?, 'BCRYPT', 22201, 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (3301, 'admin-profile-test', ?, 'BCRYPT', '管理员',
                     'ADMIN', 'ACTIVE')
                """, bcrypt);
    }

    @AfterEach
    void clearAccounts() {
        jdbcTemplate.update("DELETE FROM applicant_profile");
        jdbcTemplate.update("DELETE FROM legacy_identity_mapping");
        jdbcTemplate.update("DELETE FROM admin_account");
        jdbcTemplate.update("DELETE FROM enterprise_account");
        jdbcTemplate.update("DELETE FROM company");
        jdbcTemplate.update("DELETE FROM applicant_account");
    }

    @Test
    void readsVirtualDefaultsThenCreatesReplacesAndRejectsStaleVersion() {
        String token = login("USER", "applicant-alpha");

        ResponseEntity<Map> empty = getProfile(token);
        assertThat(empty.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(empty.getBody()).containsEntry("principalId", 1101)
                .containsEntry("username", "applicant-alpha")
                .containsEntry("displayName", "Alpha")
                .containsEntry("gender", "UNSPECIFIED")
                .containsEntry("version", 0);
        assertThat(empty.getBody().get("createdAt")).isNull();
        assertThat(empty.getBody().get("updatedAt")).isNull();

        Map<String, Object> create = profilePayload(0, " Alpha New ");
        create.put("avatarUrl", "https://example.test/avatar.png");
        create.put("phone", "+8613800000001");
        create.put("email", "ALPHA@EXAMPLE.TEST");
        create.put("gender", "FEMALE");
        create.put("schoolName", " 示例大学 ");
        create.put("majorName", " 计算机 ");
        create.put("educationLevel", "BACHELOR");
        create.put("graduationYear", 2026);

        ResponseEntity<Map> created = putProfile(token, create);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(created.getBody()).containsEntry("displayName", "Alpha New")
                .containsEntry("email", "alpha@example.test")
                .containsEntry("gender", "FEMALE")
                .containsEntry("version", 1);
        assertThat(created.getBody().get("createdAt")).isNotNull();

        Map<String, Object> clear = profilePayload(1, "Alpha Cleared");
        ResponseEntity<Map> cleared = putProfile(token, clear);
        assertThat(cleared.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cleared.getBody()).containsEntry("displayName", "Alpha Cleared")
                .containsEntry("gender", "UNSPECIFIED")
                .containsEntry("version", 2);
        assertThat(cleared.getBody().get("phone")).isNull();
        assertThat(cleared.getBody().get("schoolName")).isNull();

        assertError(
                putProfile(token, profilePayload(1, "Stale")),
                HttpStatus.CONFLICT,
                "PROFILE_VERSION_CONFLICT"
        );
        assertThat(jdbcTemplate.queryForObject(
                "SELECT nickname FROM applicant_account WHERE id = 1101",
                String.class
        )).isEqualTo("Alpha Cleared");
    }

    @Test
    void rejectsMissingUnknownAndInvalidFieldsWithGenericValidationCode() {
        String token = login("USER", "applicant-alpha");

        Map<String, Object> missingEmail = profilePayload(0, "Alpha");
        missingEmail.remove("email");
        assertError(
                putProfile(token, missingEmail),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );

        Map<String, Object> unknownPrincipal = profilePayload(0, "Alpha");
        unknownPrincipal.put("principalId", 1102);
        assertError(
                putProfile(token, unknownPrincipal),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );

        Map<String, Object> invalid = profilePayload(0, " ");
        invalid.put("phone", "not-a-phone");
        invalid.put("email", "not-an-email");
        invalid.put("gender", "UNKNOWN");
        invalid.put("graduationYear", 1899);
        assertError(
                putProfile(token, invalid),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );
    }

    @Test
    void translatesUniqueConflictsAndRollsBackAccountChanges() {
        String token = login("USER", "applicant-alpha");

        Map<String, Object> phoneConflict = profilePayload(0, "Should Roll Back");
        phoneConflict.put("phone", "+8613900000002");
        assertError(
                putProfile(token, phoneConflict),
                HttpStatus.CONFLICT,
                "PROFILE_PHONE_CONFLICT"
        );

        Map<String, Object> emailConflict = profilePayload(0, "Should Also Roll Back");
        emailConflict.put("email", "BETA@EXAMPLE.TEST");
        assertError(
                putProfile(token, emailConflict),
                HttpStatus.CONFLICT,
                "PROFILE_EMAIL_CONFLICT"
        );

        assertThat(jdbcTemplate.queryForObject(
                "SELECT nickname FROM applicant_account WHERE id = 1101",
                String.class
        )).isEqualTo("Alpha");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_profile WHERE applicant_id = 1101",
                Integer.class
        )).isZero();
    }

    @Test
    void rejectsAnonymousEnterpriseAndAdminPrincipals() {
        assertError(getProfile(null), HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED");
        assertError(
                getProfile(login("ENTERPRISE", "enterprise-profile-test")),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                getProfile(login("ADMIN", "admin-profile-test")),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
    }

    @Test
    void allowsOnlyOneConcurrentFirstWrite() throws Exception {
        String token = login("USER", "applicant-race");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> putProfile(token, profilePayload(0, "Race One")),
                    () -> putProfile(token, profilePayload(0, "Race Two"))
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
                    .containsEntry("code", "PROFILE_VERSION_CONFLICT");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM applicant_profile WHERE applicant_id = 1103",
                    Integer.class
            )).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    private Map<String, Object> profilePayload(long version, String displayName) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("displayName", displayName);
        payload.put("avatarUrl", null);
        payload.put("phone", null);
        payload.put("email", null);
        payload.put("gender", null);
        payload.put("schoolName", null);
        payload.put("majorName", null);
        payload.put("educationLevel", null);
        payload.put("graduationYear", null);
        payload.put("version", version);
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

    private ResponseEntity<Map> getProfile(String token) {
        return exchange(HttpMethod.GET, token, null);
    }

    private ResponseEntity<Map> putProfile(String token, Map<String, Object> payload) {
        return exchange(HttpMethod.PUT, token, payload);
    }

    private ResponseEntity<Map> exchange(
            HttpMethod method,
            String token,
            Map<String, Object> payload
    ) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return restTemplate.exchange(
                "/api/applicant/profile",
                method,
                new HttpEntity<>(payload, headers),
                Map.class
        );
    }

    private void assertError(
            ResponseEntity<Map> response,
            HttpStatus status,
            String code
    ) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsEntry("code", code);
        assertThat(response.getBody().get("traceId")).isNotNull();
    }
}
