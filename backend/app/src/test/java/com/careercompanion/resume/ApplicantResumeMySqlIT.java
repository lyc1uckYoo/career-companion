package com.careercompanion.resume;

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
class ApplicantResumeMySqlIT {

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
                VALUES
                    (1201, 'resume-alpha', ?, 'BCRYPT', 'Alpha', 'ACTIVE'),
                    (1202, 'resume-beta', ?, 'BCRYPT', 'Beta', 'ACTIVE')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status, submitted_at)
                VALUES
                    (22202, '简历测试已审核企业', '互联网', '上海', 3,
                     'APPROVED', CURRENT_TIMESTAMP(3))
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (2202, 'enterprise-resume-test', ?, 'BCRYPT', 22202, 'ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (3302, 'admin-resume-test', ?, 'BCRYPT', '管理员',
                     'ADMIN', 'ACTIVE')
                """, bcrypt);
    }

    @AfterEach
    void clearAccounts() {
        jdbcTemplate.update("DELETE FROM applicant_resume");
        jdbcTemplate.update("DELETE FROM applicant_profile");
        jdbcTemplate.update("DELETE FROM legacy_identity_mapping");
        jdbcTemplate.update("DELETE FROM admin_account");
        jdbcTemplate.update("DELETE FROM enterprise_account");
        jdbcTemplate.update("DELETE FROM company");
        jdbcTemplate.update("DELETE FROM applicant_account");
    }

    @Test
    void createsListsReadsAndFullyReplacesAggregate() {
        String token = login("USER", "resume-alpha");
        Map<String, Object> create = fullPayload("后端简历");
        create.put("email", "ALPHA@EXAMPLE.TEST");
        create.put("skills", List.of(
                skill("Java"),
                skill("java"),
                skill("Spring Boot")
        ));

        ResponseEntity<Map> created = exchange(
                HttpMethod.POST,
                "/api/applicant/resumes",
                token,
                create
        );

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).containsEntry("status", "DRAFT")
                .containsEntry("defaultResume", false)
                .containsEntry("version", 0)
                .containsEntry("completeness", 100)
                .containsEntry("email", "alpha@example.test");
        long resumeId = number(created.getBody(), "id");
        assertThat((List<?>) created.getBody().get("skills")).hasSize(2);

        ResponseEntity<Map> page = exchange(
                HttpMethod.GET,
                "/api/applicant/resumes?page=1&size=10",
                token,
                null
        );
        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(page.getBody()).containsEntry("page", 1)
                .containsEntry("size", 10)
                .containsEntry("total", 1);
        Map<?, ?> summary = (Map<?, ?>) ((List<?>) page.getBody().get("items")).get(0);
        assertThat(summary.containsKey("education")).isFalse();
        assertThat(summary.containsKey("experience")).isFalse();
        assertThat(summary.containsKey("skills")).isFalse();

        ResponseEntity<Map> detail = exchange(
                HttpMethod.GET,
                "/api/applicant/resumes/" + resumeId,
                token,
                null
        );
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) detail.getBody().get("education")).hasSize(1);
        assertThat((List<?>) detail.getBody().get("experience")).hasSize(1);

        Map<String, Object> replace = emptyPayload("精简简历");
        replace.put("version", 0);
        ResponseEntity<Map> replaced = exchange(
                HttpMethod.PUT,
                "/api/applicant/resumes/" + resumeId,
                token,
                replace
        );
        assertThat(replaced.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replaced.getBody()).containsEntry("title", "精简简历")
                .containsEntry("completeness", 30)
                .containsEntry("version", 1);
        assertThat((List<?>) replaced.getBody().get("education")).isEmpty();
        assertThat((List<?>) replaced.getBody().get("experience")).isEmpty();
        assertThat((List<?>) replaced.getBody().get("skills")).isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT
                    (SELECT COUNT(*) FROM resume_education WHERE resume_id = ?)
                    + (SELECT COUNT(*) FROM resume_experience WHERE resume_id = ?)
                    + (SELECT COUNT(*) FROM resume_skill WHERE resume_id = ?)
                """,
                Integer.class,
                resumeId,
                resumeId,
                resumeId
        )).isZero();
    }

    @Test
    void rejectsMissingUnknownAndInvalidAggregateWithoutPartialRows() {
        String token = login("USER", "resume-alpha");

        Map<String, Object> missing = fullPayload("缺字段");
        missing.remove("skills");
        assertError(
                exchange(HttpMethod.POST, "/api/applicant/resumes", token, missing),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );

        Map<String, Object> unknown = fullPayload("越界字段");
        unknown.put("applicantId", 1202);
        assertError(
                exchange(HttpMethod.POST, "/api/applicant/resumes", token, unknown),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );

        Map<String, Object> invalidPeriod = fullPayload("非法日期");
        invalidPeriod.put("education", List.of(education(
                "2022-09",
                "2026-06",
                true
        )));
        assertError(
                exchange(
                        HttpMethod.POST,
                        "/api/applicant/resumes",
                        token,
                        invalidPeriod
                ),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );

        assertError(
                exchange(
                        HttpMethod.GET,
                        "/api/applicant/resumes?page=abc&size=10",
                        token,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_resume WHERE applicant_id = 1201",
                Integer.class
        )).isZero();

        long resumeId = createResume(token, fullPayload("缺失版本"));
        assertError(
                exchange(
                        HttpMethod.DELETE,
                        "/api/applicant/resumes/" + resumeId,
                        token,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_resume WHERE applicant_id = 1201",
                Integer.class
        )).isEqualTo(1);
    }

    @Test
    void acceptsAllTemplatesAndPaginatesWithoutChildCollections() {
        String token = login("USER", "resume-alpha");
        for (String template : List.of(
                "BASIC_01",
                "CREATIVE_01",
                "BUSINESS_01"
        )) {
            Map<String, Object> payload = emptyPayload(template);
            payload.put("templateCode", template);
            createResume(token, payload);
        }

        ResponseEntity<Map> firstPage = exchange(
                HttpMethod.GET,
                "/api/applicant/resumes?page=1&size=2",
                token,
                null
        );
        ResponseEntity<Map> secondPage = exchange(
                HttpMethod.GET,
                "/api/applicant/resumes?page=2&size=2",
                token,
                null
        );

        assertThat(firstPage.getBody()).containsEntry("total", 3);
        assertThat((List<?>) firstPage.getBody().get("items")).hasSize(2);
        assertThat((List<?>) secondPage.getBody().get("items")).hasSize(1);
        assertError(
                exchange(
                        HttpMethod.GET,
                        "/api/applicant/resumes?page=1&size=21",
                        token,
                        null
                ),
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED"
        );
    }

    @Test
    void enforcesStatusAndSingleDefaultRulesWithVersionChanges() {
        String token = login("USER", "resume-alpha");
        long firstId = createResume(token, fullPayload("第一份"));

        ResponseEntity<Map> firstActive = changeStatus(
                token,
                firstId,
                "ACTIVE",
                0
        );
        assertThat(firstActive.getBody()).containsEntry("version", 1);
        ResponseEntity<Map> firstDefault = setDefault(token, firstId, 1);
        assertThat(firstDefault.getBody()).containsEntry("defaultResume", true)
                .containsEntry("version", 2);

        long secondId = createResume(token, fullPayload("第二份"));
        assertError(
                setDefault(token, secondId, 0),
                HttpStatus.CONFLICT,
                "RESUME_DEFAULT_REQUIRES_ACTIVE"
        );
        changeStatus(token, secondId, "ACTIVE", 0);
        ResponseEntity<Map> secondDefault = setDefault(token, secondId, 1);
        assertThat(secondDefault.getBody()).containsEntry("defaultResume", true)
                .containsEntry("version", 2);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_resume WHERE applicant_id=1201 AND is_default=1",
                Integer.class
        )).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT version FROM applicant_resume WHERE id=?",
                Long.class,
                firstId
        )).isEqualTo(3L);

        assertError(
                changeStatus(token, secondId, "ARCHIVED", 2),
                HttpStatus.CONFLICT,
                "RESUME_DEFAULT_STATUS_CONFLICT"
        );

        long thirdId = createResume(token, fullPayload("第三份"));
        changeStatus(token, thirdId, "ACTIVE", 0);
        changeStatus(token, thirdId, "ARCHIVED", 1);
        assertError(
                changeStatus(token, thirdId, "ACTIVE", 2),
                HttpStatus.CONFLICT,
                "RESUME_STATUS_TRANSITION_INVALID"
        );
    }

    @Test
    void returnsSameNotFoundForEveryForeignAggregateOperation() {
        String betaToken = login("USER", "resume-beta");
        long betaResumeId = createResume(betaToken, fullPayload("Beta 私有简历"));
        String alphaToken = login("USER", "resume-alpha");

        assertError(
                exchange(
                        HttpMethod.GET,
                        "/api/applicant/resumes/" + betaResumeId,
                        alphaToken,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "RESUME_NOT_FOUND"
        );

        Map<String, Object> replace = emptyPayload("越权替换");
        replace.put("version", 0);
        assertError(
                exchange(
                        HttpMethod.PUT,
                        "/api/applicant/resumes/" + betaResumeId,
                        alphaToken,
                        replace
                ),
                HttpStatus.NOT_FOUND,
                "RESUME_NOT_FOUND"
        );
        assertError(
                changeStatus(alphaToken, betaResumeId, "ACTIVE", 0),
                HttpStatus.NOT_FOUND,
                "RESUME_NOT_FOUND"
        );
        assertError(
                setDefault(alphaToken, betaResumeId, 0),
                HttpStatus.NOT_FOUND,
                "RESUME_NOT_FOUND"
        );
        assertError(
                exchange(
                        HttpMethod.DELETE,
                        "/api/applicant/resumes/" + betaResumeId + "?version=0",
                        alphaToken,
                        null
                ),
                HttpStatus.NOT_FOUND,
                "RESUME_NOT_FOUND"
        );

        assertThat(jdbcTemplate.queryForObject(
                "SELECT title FROM applicant_resume WHERE id=?",
                String.class,
                betaResumeId
        )).isEqualTo("Beta 私有简历");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM resume_education WHERE resume_id=?",
                Integer.class,
                betaResumeId
        )).isEqualTo(1);
    }

    @Test
    void rejectsAnonymousEnterpriseAndAdminPrincipals() {
        assertError(
                exchange(HttpMethod.GET, "/api/applicant/resumes", null, null),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );
        assertError(
                exchange(
                        HttpMethod.GET,
                        "/api/applicant/resumes",
                        login("ENTERPRISE", "enterprise-resume-test"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
        assertError(
                exchange(
                        HttpMethod.GET,
                        "/api/applicant/resumes",
                        login("ADMIN", "admin-resume-test"),
                        null
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
    }

    @Test
    void allowsOnlyOneConcurrentReplaceForTheSameVersion() throws Exception {
        String token = login("USER", "resume-alpha");
        long resumeId = createResume(token, fullPayload("并发原始"));
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Map<String, Object> first = fullPayload("并发一");
            first.put("version", 0);
            Map<String, Object> second = fullPayload("并发二");
            second.put("version", 0);
            List<Callable<ResponseEntity<Map>>> calls = List.of(
                    () -> exchange(
                            HttpMethod.PUT,
                            "/api/applicant/resumes/" + resumeId,
                            token,
                            first
                    ),
                    () -> exchange(
                            HttpMethod.PUT,
                            "/api/applicant/resumes/" + resumeId,
                            token,
                            second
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
                    .containsEntry("code", "RESUME_VERSION_CONFLICT");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT version FROM applicant_resume WHERE id=?",
                    Long.class,
                    resumeId
            )).isEqualTo(1L);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM resume_education WHERE resume_id=?",
                    Integer.class,
                    resumeId
            )).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void deletesDefaultAggregateWithChildrenWithoutPromotingAnotherResume() {
        String token = login("USER", "resume-alpha");
        long defaultId = createResume(token, fullPayload("待删除默认"));
        changeStatus(token, defaultId, "ACTIVE", 0);
        setDefault(token, defaultId, 1);
        long remainingId = createResume(token, fullPayload("保留草稿"));

        ResponseEntity<Map> deleted = exchange(
                HttpMethod.DELETE,
                "/api/applicant/resumes/" + defaultId + "?version=2",
                token,
                null
        );

        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_resume WHERE id=?",
                Integer.class,
                defaultId
        )).isZero();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT
                    (SELECT COUNT(*) FROM resume_education WHERE resume_id = ?)
                    + (SELECT COUNT(*) FROM resume_experience WHERE resume_id = ?)
                    + (SELECT COUNT(*) FROM resume_skill WHERE resume_id = ?)
                """,
                Integer.class,
                defaultId,
                defaultId,
                defaultId
        )).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_resume WHERE applicant_id=1201 AND is_default=1",
                Integer.class
        )).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_resume WHERE id=?",
                Integer.class,
                remainingId
        )).isEqualTo(1);
    }

    private long createResume(String token, Map<String, Object> payload) {
        ResponseEntity<Map> response = exchange(
                HttpMethod.POST,
                "/api/applicant/resumes",
                token,
                payload
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return number(response.getBody(), "id");
    }

    private ResponseEntity<Map> changeStatus(
            String token,
            long resumeId,
            String status,
            long version
    ) {
        return exchange(
                HttpMethod.PATCH,
                "/api/applicant/resumes/" + resumeId + "/status",
                token,
                Map.of("status", status, "version", version)
        );
    }

    private ResponseEntity<Map> setDefault(
            String token,
            long resumeId,
            long version
    ) {
        return exchange(
                HttpMethod.PUT,
                "/api/applicant/resumes/" + resumeId + "/default",
                token,
                Map.of("version", version)
        );
    }

    private Map<String, Object> fullPayload(String title) {
        Map<String, Object> payload = emptyPayload(title);
        payload.put("description", "完整聚合");
        payload.put("targetPosition", "Java 后端工程师");
        payload.put("education", List.of(education(
                "2022-09",
                "2026-06",
                false
        )));
        payload.put("experience", List.of(experience()));
        payload.put("skills", List.of(skill("Java"), skill("Spring Boot")));
        return payload;
    }

    private Map<String, Object> emptyPayload(String title) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("description", null);
        payload.put("templateCode", "BASIC_01");
        payload.put("name", "Alpha Applicant");
        payload.put("phone", "+8613800001201");
        payload.put("email", "alpha@example.test");
        payload.put("targetPosition", null);
        payload.put("avatarUrl", null);
        payload.put("education", List.of());
        payload.put("experience", List.of());
        payload.put("skills", List.of());
        return payload;
    }

    private Map<String, Object> education(
            String startMonth,
            String endMonth,
            boolean current
    ) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("schoolName", "示例大学");
        item.put("majorName", "计算机科学");
        item.put("degree", "本科");
        item.put("startMonth", startMonth);
        item.put("endMonth", endMonth);
        item.put("current", current);
        item.put("description", null);
        return item;
    }

    private Map<String, Object> experience() {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("companyName", "示例科技");
        item.put("position", "Java 实习生");
        item.put("employmentType", "INTERNSHIP");
        item.put("startMonth", "2025-07");
        item.put("endMonth", null);
        item.put("current", true);
        item.put("description", "参与后端开发");
        return item;
    }

    private Map<String, Object> skill(String name) {
        return Map.of("name", name);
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

    private ResponseEntity<Map> exchange(
            HttpMethod method,
            String path,
            String token,
            Map<String, Object> body
    ) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return restTemplate.exchange(
                path,
                method,
                new HttpEntity<>(body, headers),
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

    private long number(Map body, String key) {
        return ((Number) body.get(key)).longValue();
    }
}
