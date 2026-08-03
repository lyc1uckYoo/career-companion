package com.careercompanion.portal;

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
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("identity")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "CAREERCOMPANION_RUN_MYSQL_IT", matches = "true")
class PublicPortalCollectionsMySqlIT {
    private static final String PASSWORD = "PortalDemo123!";
    private static final long APPLICANT_ID = 99301L;
    private static final long SECOND_APPLICANT_ID = 99302L;
    private static final long COMPANY_ID = 99311L;
    private static final long JOB_ID = 99321L;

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
                    (id,username,password_hash,password_algorithm,nickname,status)
                VALUES
                    (99301,'portal-applicant',?,'BCRYPT','Portal Applicant','ACTIVE'),
                    (99302,'portal-second',?,'BCRYPT','Second Applicant','ACTIVE')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id,username,password_hash,password_algorithm,nickname,role_code,status)
                VALUES
                    (99303,'portal-admin',?,'BCRYPT','Portal Admin','ADMIN','ACTIVE')
                """, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO public_school(id,name,type,location,sort_order)
                VALUES(99301,'Portal University','综合类','Hangzhou',1)
                """);
        jdbcTemplate.update("""
                INSERT INTO public_major(id,name,category,sort_order)
                VALUES(99301,'Agent Engineering','工学',1)
                """);
        jdbcTemplate.update("""
                INSERT INTO school_blessing(id,content)
                VALUES(99301,'Build a career with courage.')
                """);
        jdbcTemplate.update("""
                INSERT INTO success_testimonial(id,avatar,name,title,text,sort_order)
                VALUES(99301,'P','Portal Graduate','Backend Engineer',
                       'Found a verified opportunity.',1)
                """);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id,name,industry,city,scale_code,description,address,
                     review_status,submitted_at)
                VALUES
                    (99311,'Portal Verified Company','Artificial Intelligence',
                     'Hangzhou',3,'Build practical AI products.','West Lake',
                     'APPROVED','2026-07-01 00:00:00.000'),
                    (99315,'Portal Growth Company','Artificial Intelligence',
                     'Hangzhou',4,'Build growing AI platforms.','Binjiang',
                     'APPROVED','2026-07-02 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id,username,password_hash,password_algorithm,company_id,status)
                VALUES
                    (99312,'portal-enterprise',?,'BCRYPT',99311,'ACTIVE'),
                    (99316,'portal-growth-enterprise',?,'BCRYPT',99315,'ACTIVE')
                """, bcrypt, bcrypt);
        jdbcTemplate.update("""
                INSERT INTO job_position (
                    id,company_id,title,employment_type,city,salary_min,salary_max,
                    experience_level,education_level,major_requirement,description,
                    requirements,responsibilities,urgent,lifecycle_status,version,
                    content_version,submitted_content_version,approved_content_version,
                    submitted_at,published_at,expires_at
                ) VALUES
                    (99321,99311,'AI Agent Backend Engineer','CAMPUS_FULL_TIME',
                     'Hangzhou',18000,28000,'FRESH_GRADUATE','BACHELOR',
                     'Computer Science','Build reliable Agent applications.',
                     'Know Java, Spring Boot and LLM applications.',
                     'Own API and workflow delivery.',TRUE,'PUBLISHED',1,0,0,0,
                     '2026-07-01 00:00:00.000','2026-07-02 00:00:00.000',
                     DATE_ADD(CURRENT_TIMESTAMP(3),INTERVAL 30 DAY)),
                    (99322,99311,'Hidden Draft Engineer','FULL_TIME',
                     'Hangzhou',10000,12000,'FRESH_GRADUATE','BACHELOR',
                     'Computer Science','Hidden draft.','Not public.',NULL,
                     FALSE,'DRAFT',0,0,NULL,NULL,NULL,NULL,
                     DATE_ADD(CURRENT_TIMESTAMP(3),INTERVAL 30 DAY)),
                    (99323,99315,'Newer Java Platform Engineer','CAMPUS_FULL_TIME',
                     'Hangzhou',17000,26000,'FRESH_GRADUATE','BACHELOR',
                     'Computer Science','Build Java platforms.','Know Java.',NULL,
                     FALSE,'PUBLISHED',1,0,0,0,
                     '2026-07-03 00:00:00.000','2026-07-04 00:00:00.000',
                     DATE_ADD(CURRENT_TIMESTAMP(3),INTERVAL 30 DAY)),
                    (99324,99315,'Agent Platform Engineer','CAMPUS_FULL_TIME',
                     'Hangzhou',16000,25000,'FRESH_GRADUATE','BACHELOR',
                     'Computer Science','Build Agent platforms.',
                     'Know Java and Agent.',NULL,FALSE,'PUBLISHED',1,0,0,0,
                     '2026-07-02 00:00:00.000','2026-07-03 00:00:00.000',
                     DATE_ADD(CURRENT_TIMESTAMP(3),INTERVAL 30 DAY))
                """);
        jdbcTemplate.update("""
                INSERT INTO job_position_tag
                    (job_id,normalized_value,display_value,sort_order)
                VALUES
                    (99321,'java','Java',0),
                    (99321,'agent','Agent',1),
                    (99323,'java','Java',0),
                    (99324,'java','Java',0),
                    (99324,'agent','Agent',1)
                """);
    }

    @Test
    @SuppressWarnings("unchecked")
    void servesPublicDataAndPersistsApplicantRelationsWithIsolation() {
        Map<String, Object> companyPage = (Map<String, Object>) data(exchange(
                "/api/companies?keywords=Verified&page=1&size=10",
                HttpMethod.GET, null));
        assertThat((List<Map<String, Object>>) companyPage.get("items"))
                .singleElement()
                .satisfies(item -> assertThat(item)
                        .containsEntry("name", "Portal Verified Company"));

        assertThat((List<Map<String, Object>>) data(exchange(
                "/api/public/home/jobs?tab=HOT&size=6",
                HttpMethod.GET, null)))
                .extracting(item -> ((Number) item.get("jobId")).longValue())
                .contains(JOB_ID);
        assertThat((List<Map<String, Object>>) data(exchange(
                "/api/public/home/companies?size=6",
                HttpMethod.GET, null)))
                .extracting(item -> ((Number) item.get("id")).longValue())
                .startsWith(99315L, COMPANY_ID);
        assertThat((List<Map<String, Object>>) data(exchange(
                "/api/jobs/" + JOB_ID + "/related?limit=4",
                HttpMethod.GET, null)))
                .extracting(item -> ((Number) item.get("jobId")).longValue())
                .startsWith(99324L, 99323L);
        assertThat((List<?>) data(exchange(
                "/api/jobs/options?companyId=99315&keywords=Platform&limit=10",
                HttpMethod.GET, null))).hasSize(2);
        assertThat((List<?>) data(exchange(
                "/api/public-data/schools", HttpMethod.GET, null))).isNotEmpty();
        assertThat((List<?>) data(exchange(
                "/api/public-data/majors", HttpMethod.GET, null))).isNotEmpty();
        assertThat((List<?>) data(exchange(
                "/api/public-data/school-blessings", HttpMethod.GET, null))).isNotEmpty();

        assertThat(exchange(
                "/api/applicant/collections/jobs/" + JOB_ID,
                HttpMethod.PUT, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange(
                "/api/applicant/collections/jobs/" + JOB_ID,
                HttpMethod.PUT, login("ENTERPRISE", "portal-enterprise"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange(
                "/api/applicant/collections/jobs/" + JOB_ID,
                HttpMethod.PUT, login("ADMIN", "portal-admin"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        String token = login("USER", "portal-applicant");
        assertThat((Map<String, Object>) data(exchange(
                "/api/applicant/collections/jobs/" + JOB_ID,
                HttpMethod.PUT, token)))
                .containsEntry("targetId", (int) JOB_ID)
                .containsEntry("active", true);
        runConcurrentPuts(token);
        data(exchange(
                "/api/applicant/follows/companies/" + COMPANY_ID,
                HttpMethod.PUT, token));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_job_collection WHERE applicant_id=? AND job_id=?",
                Integer.class, APPLICANT_ID, JOB_ID)).isOne();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM applicant_company_follow WHERE applicant_id=? AND company_id=?",
                Integer.class, APPLICANT_ID, COMPANY_ID)).isOne();
        jdbcTemplate.update("""
                UPDATE applicant_job_collection
                SET created_at=TIMESTAMPADD(SECOND,-1,CURRENT_TIMESTAMP(3))
                WHERE applicant_id=? AND job_id=?
                """, APPLICANT_ID, JOB_ID);
        jdbcTemplate.update("""
                UPDATE applicant_company_follow
                SET created_at=TIMESTAMPADD(SECOND,-1,CURRENT_TIMESTAMP(3))
                WHERE applicant_id=? AND company_id=?
                """, APPLICANT_ID, COMPANY_ID);
        assertThat(((Number) data(exchange(
                "/api/applicant/collections/recent-count?days=2",
                HttpMethod.GET, token))).intValue()).isEqualTo(2);
        jdbcTemplate.update("""
                UPDATE applicant_company_follow
                SET created_at=TIMESTAMPADD(SECOND,1,CURRENT_TIMESTAMP(3))
                WHERE applicant_id=? AND company_id=?
                """, APPLICANT_ID, COMPANY_ID);
        assertThat(((Number) data(exchange(
                "/api/applicant/collections/recent-count?days=2",
                HttpMethod.GET, token))).intValue()).isOne();
        assertThat(exchange(
                "/api/applicant/collections/jobs/99322",
                HttpMethod.PUT, token).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(exchange(
                "/api/applicant/collections/jobs?page=1&size=20&employmentType=INVALID",
                HttpMethod.GET, token).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        Map<String, Object> jobs = (Map<String, Object>) data(exchange(
                "/api/applicant/collections/jobs?page=1&size=20",
                HttpMethod.GET, token));
        assertThat((List<Map<String, Object>>) jobs.get("items")).singleElement()
                .satisfies(item -> {
                    Map<String, Object> job = (Map<String, Object>) item.get("job");
                    assertThat(job).containsEntry("title", "AI Agent Backend Engineer");
                    assertThat(job).doesNotContainKeys(
                            "requirements", "responsibilities", "address");
                });
        Map<String, Object> filteredOut = (Map<String, Object>) data(exchange(
                "/api/applicant/collections/jobs?page=1&size=20&city=Shanghai",
                HttpMethod.GET, token));
        assertThat((List<?>) filteredOut.get("items")).isEmpty();
        Map<String, Object> filteredIn = (Map<String, Object>) data(exchange(
                "/api/applicant/collections/jobs?page=1&size=20"
                        + "&employmentType=CAMPUS_FULL_TIME&companyScale=3&sort=SALARY",
                HttpMethod.GET, token));
        assertThat((List<?>) filteredIn.get("items")).hasSize(1);

        String second = login("USER", "portal-second");
        Map<String, Object> secondJobs = (Map<String, Object>) data(exchange(
                "/api/applicant/collections/jobs?page=1&size=20",
                HttpMethod.GET, second));
        assertThat((List<?>) secondJobs.get("items")).isEmpty();

        data(exchange(
                "/api/applicant/collections/jobs/" + JOB_ID,
                HttpMethod.DELETE, token));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT active FROM applicant_job_collection WHERE applicant_id=? AND job_id=?",
                Boolean.class, APPLICANT_ID, JOB_ID)).isFalse();
        assertThat(SECOND_APPLICANT_ID).isNotEqualTo(APPLICANT_ID);
    }

    private void runConcurrentPuts(String token) {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Integer>> calls = IntStream.range(0, 4)
                    .mapToObj(ignored -> (Callable<Integer>) () -> exchange(
                            "/api/applicant/collections/jobs/" + JOB_ID,
                            HttpMethod.PUT, token).getStatusCode().value())
                    .toList();
            assertThat(executor.invokeAll(calls)).allSatisfy(future ->
                    assertThat(future.get()).isEqualTo(HttpStatus.OK.value()));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        } finally {
            executor.shutdownNow();
        }
    }

    private String login(String principalType, String username) {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/auth/login",
                Map.of("principalType", principalType, "username", username,
                        "password", PASSWORD),
                Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return (String) response.getBody().get("accessToken");
    }

    private ResponseEntity<Map> exchange(String path, HttpMethod method, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return restTemplate.exchange(
                URI.create(restTemplate.getRootUri() + path),
                method,
                new HttpEntity<>(null, headers),
                Map.class);
    }

    private Object data(ResponseEntity<Map> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsEntry("code", "OK");
        return response.getBody().get("data");
    }
}
