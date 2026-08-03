package com.careercompanion.auth;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("identity")
@EnabledIfEnvironmentVariable(named = "CAREERCOMPANION_RUN_MYSQL_IT", matches = "true")
class UnifiedAuthorizationMySqlIT {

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
                    (20101, '授权测试已审核企业', '互联网', '上海', 3,
                     'APPROVED', CURRENT_TIMESTAMP(3)),
                    (20102, '授权测试待审核企业', NULL, NULL, NULL,
                     'DRAFT', NULL)
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (2001, 'active-enterprise', ?, 'BCRYPT', 20101, 'ACTIVE'),
                    (2002, 'pending-enterprise', ?, 'BCRYPT', 20102, 'PENDING_REVIEW')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname, role_code, status)
                VALUES
                    (3001, 'admin', ?, 'BCRYPT', '管理员', 'ADMIN', 'ACTIVE'),
                    (3002, 'super-admin', ?, 'BCRYPT', '超级管理员', 'SUPER_ADMIN', 'ACTIVE')
                """, bcrypt, bcrypt);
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
    void enforcesDatabaseBackedPermissionMatrixOverHttp() {
        String userToken = login("USER", "applicant");
        String activeEnterpriseToken = login("ENTERPRISE", "active-enterprise");
        String pendingEnterpriseToken = login("ENTERPRISE", "pending-enterprise");
        String adminToken = login("ADMIN", "admin");
        String superAdminToken = login("ADMIN", "super-admin");

        assertPermissions(
                userToken,
                "APPLICANT_SELF_MANAGE",
                "IDENTITY_SELF_READ"
        );
        assertPermissions(
                pendingEnterpriseToken,
                "ENTERPRISE_PROFILE_MANAGE",
                "IDENTITY_SELF_READ"
        );
        assertPermissions(
                activeEnterpriseToken,
                "ENTERPRISE_JOB_MANAGE",
                "ENTERPRISE_PROFILE_MANAGE",
                "IDENTITY_SELF_READ"
        );
        assertPermissions(
                adminToken,
                "ADMIN_ENTERPRISE_REVIEW",
                "ADMIN_JOB_REVIEW",
                "ADMIN_NOTIFICATION_MANAGE",
                "IDENTITY_SELF_READ"
        );
        assertPermissions(
                superAdminToken,
                "ADMIN_ACCOUNT_MANAGE",
                "ADMIN_ENTERPRISE_REVIEW",
                "ADMIN_JOB_REVIEW",
                "ADMIN_NOTIFICATION_MANAGE",
                "IDENTITY_SELF_READ"
        );

        assertAllowed("/test/rbac/applicant", userToken);
        assertForbidden("/test/rbac/enterprise-job", userToken);

        assertAllowed("/test/rbac/enterprise-profile", pendingEnterpriseToken);
        assertForbidden("/test/rbac/enterprise-job", pendingEnterpriseToken);
        assertAllowed("/test/rbac/enterprise-profile", activeEnterpriseToken);
        assertAllowed("/test/rbac/enterprise-job", activeEnterpriseToken);

        assertAllowed("/test/rbac/admin-review", adminToken);
        assertAllowed("/test/rbac/admin-announcement", adminToken);
        assertForbidden("/test/rbac/admin-account", adminToken);
        assertAllowed("/test/rbac/admin-announcement", superAdminToken);
        assertAllowed("/test/rbac/admin-account", superAdminToken);

        assertError(
                get("/api/auth/permissions", null),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );
        assertError(
                getWithAuthorization("/api/health", "Basic unsupported"),
                HttpStatus.UNAUTHORIZED,
                "AUTH_TOKEN_INVALID"
        );

        jdbcTemplate.update(
                "UPDATE applicant_account SET status = 'DISABLED' WHERE id = 1001"
        );
        assertError(
                get("/api/auth/permissions", userToken),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
    }

    @SuppressWarnings("unchecked")
    private void assertPermissions(String token, String... expected) {
        ResponseEntity<Map> response = get("/api/auth/permissions", token);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat((List<String>) response.getBody().get("permissions"))
                .containsExactly(expected);
    }

    private void assertAllowed(String path, String token) {
        assertThat(get(path, token).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private void assertForbidden(String path, String token) {
        assertError(get(path, token), HttpStatus.FORBIDDEN, "AUTH_FORBIDDEN");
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

    private ResponseEntity<Map> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return restTemplate.exchange(
                path,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                Map.class
        );
    }

    private ResponseEntity<Map> getWithAuthorization(String path, String authorization) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", authorization);
        return restTemplate.exchange(
                path,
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
}

@RestController
@Profile("identity")
@RequestMapping("/test/rbac")
class RbacTestController {

    @GetMapping("/applicant")
    @RequirePermission(Permission.APPLICANT_SELF_MANAGE)
    Map<String, Object> applicant() {
        return allowed();
    }

    @GetMapping("/enterprise-profile")
    @RequirePermission(Permission.ENTERPRISE_PROFILE_MANAGE)
    Map<String, Object> enterpriseProfile() {
        return allowed();
    }

    @GetMapping("/enterprise-job")
    @RequirePermission(Permission.ENTERPRISE_JOB_MANAGE)
    Map<String, Object> enterpriseJob() {
        return allowed();
    }

    @GetMapping("/admin-review")
    @RequirePermission({
            Permission.ADMIN_ENTERPRISE_REVIEW,
            Permission.ADMIN_JOB_REVIEW
    })
    Map<String, Object> adminReview() {
        return allowed();
    }

    @GetMapping("/admin-account")
    @RequirePermission(Permission.ADMIN_ACCOUNT_MANAGE)
    Map<String, Object> adminAccount() {
        return allowed();
    }

    @GetMapping("/admin-announcement")
    @RequirePermission(Permission.ADMIN_NOTIFICATION_MANAGE)
    Map<String, Object> adminAnnouncement() {
        return allowed();
    }

    private Map<String, Object> allowed() {
        return Map.of(
                "allowed",
                true,
                "principalType",
                PrincipalContext.require().principalType().name()
        );
    }
}
