package com.careercompanion.auth;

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
import org.springframework.test.context.TestPropertySource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("identity")
@TestPropertySource(properties = "career-companion.security.jwt.ttl-seconds=1")
@EnabledIfEnvironmentVariable(named = "CAREERCOMPANION_RUN_MYSQL_IT", matches = "true")
class UnifiedAuthenticationMySqlIT {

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
                    (id, username, password_hash, password_algorithm, nickname, status)
                VALUES (1001, 'applicant', ?, 'BCRYPT', '求职者', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status, submitted_at)
                VALUES
                    (20101, '认证测试已审核企业', '互联网', '上海', 3,
                     'APPROVED', CURRENT_TIMESTAMP(3)),
                    (20102, '认证测试待审核企业', NULL, NULL, NULL,
                     'DRAFT', NULL)
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES (2001, 'enterprise', ?, 'BCRYPT', 20101, 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname, role_code, status)
                VALUES (3001, 'admin', ?, 'BCRYPT', '管理员', 'ADMIN', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname, status)
                VALUES (1002, 'reset-user', ?, 'BCRYPT', '待重置用户', 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO legacy_identity_mapping
                    (source_system, source_table, source_id, principal_type, principal_id,
                     migration_status, credential_state)
                VALUES ('RAGENT', 't_user', 9002, 'USER', 1002, 'PENDING', 'RESET_REQUIRED')
                """);
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname, status)
                VALUES (1003, 'disabled-user', ?, 'BCRYPT', '禁用用户', 'DISABLED')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (2002, 'pending-enterprise', ?, 'BCRYPT', 20102, 'PENDING_REVIEW')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname, status)
                VALUES (1004, 'legacy-user', ?, 'LEGACY_MD5', '旧密码用户', 'ACTIVE')
                """, md5Hex("legacy-password"));
    }

    @AfterEach
    void clearAccounts() {
        jdbcTemplate.update("DELETE FROM legacy_identity_mapping");
        jdbcTemplate.update("DELETE FROM admin_account");
        jdbcTemplate.update("DELETE FROM enterprise_account");
        jdbcTemplate.update("DELETE FROM company");
        jdbcTemplate.update("DELETE FROM applicant_account");
    }

    @Test
    void authenticatesThreePrincipalTypesAndEnforcesFailureBoundaries() throws Exception {
        verifySuccessfulLogin("USER", "applicant", 1001L, "USER");
        verifySuccessfulLogin("ENTERPRISE", "enterprise", 2001L, "ENTERPRISE");
        verifySuccessfulLogin(
                "ENTERPRISE", "pending-enterprise", 2002L, "ENTERPRISE"
        );
        String adminToken = verifySuccessfulLogin("ADMIN", "admin", 3001L, "ADMIN");

        assertError(
                login("USER", "missing", PASSWORD),
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS"
        );
        assertError(
                login("GUEST", "applicant", PASSWORD),
                HttpStatus.BAD_REQUEST,
                "AUTH_REQUEST_INVALID"
        );
        assertError(
                login("USER", "applicant", "wrong"),
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS"
        );
        assertError(
                login("USER", "disabled-user", PASSWORD),
                HttpStatus.FORBIDDEN,
                "AUTH_ACCOUNT_DISABLED"
        );
        assertError(
                login("USER", "reset-user", PASSWORD),
                HttpStatus.FORBIDDEN,
                "AUTH_PASSWORD_RESET_REQUIRED"
        );

        assertError(me(null), HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED");
        assertError(
                me(adminToken.substring(0, adminToken.length() - 1) + "x"),
                HttpStatus.UNAUTHORIZED,
                "AUTH_TOKEN_INVALID"
        );

        assertError(
                login("USER", "legacy-user", "wrong"),
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS"
        );
        assertThat(passwordAlgorithm(1004L)).isEqualTo("LEGACY_MD5");
        verifySuccessfulLogin("USER", "legacy-user", 1004L, "USER", "legacy-password");
        assertThat(passwordAlgorithm(1004L)).isEqualTo("BCRYPT");

        Thread.sleep(1100);
        assertError(me(adminToken), HttpStatus.UNAUTHORIZED, "AUTH_TOKEN_INVALID");
    }

    private String verifySuccessfulLogin(
            String principalType,
            String username,
            long expectedId,
            String expectedRole
    ) {
        return verifySuccessfulLogin(principalType, username, expectedId, expectedRole, PASSWORD);
    }

    @SuppressWarnings("unchecked")
    private String verifySuccessfulLogin(
            String principalType,
            String username,
            long expectedId,
            String expectedRole,
            String password
    ) {
        ResponseEntity<Map> loginResponse = login(principalType, username, password);
        assertThat(loginResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> loginBody = loginResponse.getBody();
        assertThat(loginBody).isNotNull();
        String token = (String) loginBody.get("accessToken");
        assertThat(token).isNotBlank();

        ResponseEntity<Map> meResponse = me(token);
        assertThat(meResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> principal = meResponse.getBody();
        assertThat(principal).isNotNull();
        assertThat(((Number) principal.get("principalId")).longValue()).isEqualTo(expectedId);
        assertThat(principal.get("principalType")).isEqualTo(principalType);
        assertThat((Iterable<String>) principal.get("roles")).containsExactly(expectedRole);
        return token;
    }

    private ResponseEntity<Map> login(String principalType, String username, String password) {
        return restTemplate.postForEntity(
                "/api/auth/login",
                Map.of(
                        "principalType", principalType,
                        "username", username,
                        "password", password
                ),
                Map.class
        );
    }

    private ResponseEntity<Map> me(String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return restTemplate.exchange(
                "/api/auth/me",
                HttpMethod.GET,
                new HttpEntity<>(headers),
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
        assertThat(response.getBody().get("code")).isEqualTo(expectedCode);
        assertThat(response.getBody().get("traceId")).isNotNull();
    }

    private String passwordAlgorithm(long id) {
        return jdbcTemplate.queryForObject(
                "SELECT password_algorithm FROM applicant_account WHERE id = ?",
                String.class,
                id
        );
    }

    private String md5Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
