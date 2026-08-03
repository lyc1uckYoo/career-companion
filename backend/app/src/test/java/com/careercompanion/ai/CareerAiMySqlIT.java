package com.careercompanion.ai;

import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.careercompanion.recruitment.ai.application.AiViews;
import com.careercompanion.recruitment.ai.application.CareerAiService;
import com.careercompanion.recruitment.resume.application.ResumeException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("identity")
@EnabledIfEnvironmentVariable(
        named = "CAREERCOMPANION_RUN_MYSQL_IT",
        matches = "true"
)
class CareerAiMySqlIT {

    private static final long APPLICANT_ID = 89701L;
    private static final long RESUME_ID = 89711L;
    private static final String MODEL = "task-0039-mock";
    private static final String API_KEY = "task-0039-local-mock-key";
    private static final String BCRYPT =
            "$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS";

    private static HttpServer server;
    private static String baseUrl;

    @Autowired
    private AiConfigService configService;
    @Autowired
    private CareerAiService careerAiService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void startModelStub() throws IOException {
        ObjectMapper objectMapper = new ObjectMapper();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            String request = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            );
            String content = request.contains("推荐 4 个岗位方向")
                    ? """
                    {"jobs":[{"title":"Java 后端工程师","category":"后端开发",
                    "reason":"技能与项目经历匹配。建议重点展示数据库与接口设计。",
                    "keywords":["Java","Spring Boot","MySQL"],"matchScore":91}]}
                    """
                    : "## 综合评分\n\n88 分\n\n## 修改建议\n\n- 补充量化成果";
            byte[] response = objectMapper.writeValueAsBytes(Map.of(
                    "choices", List.of(Map.of(
                            "message", Map.of("content", content)
                    ))
            ));
            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "application/json; charset=utf-8"
            );
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    @AfterAll
    static void stopModelStub() {
        if (server != null) {
            server.stop(0);
        }
    }

    @BeforeEach
    void seedResume() {
        jdbcTemplate.update("""
                INSERT INTO applicant_account (
                    id, username, password_hash, password_algorithm,
                    nickname, status
                ) VALUES (
                    ?, 'career-ai-mysql-user', ?, 'BCRYPT',
                    'AI 持久化用户', 'ACTIVE'
                )
                ON DUPLICATE KEY UPDATE
                    nickname = VALUES(nickname), status = 'ACTIVE'
                """, APPLICANT_ID, BCRYPT);
        jdbcTemplate.update("""
                INSERT INTO applicant_resume (
                    id, applicant_id, title, description, status, is_default,
                    template_code, name, phone, email, target_position,
                    completeness, version
                ) VALUES (
                    ?, ?, 'TASK-0039 AI 验证简历', '固定开发库验证数据',
                    'ACTIVE', FALSE, 'BASIC_01', 'AI 验证用户',
                    '13800009701', 'career-ai@example.local',
                    'Java 后端工程师', 90, 0
                )
                ON DUPLICATE KEY UPDATE
                    title = VALUES(title),
                    status = 'ACTIVE',
                    target_position = VALUES(target_position),
                    completeness = 90
                """, RESUME_ID, APPLICANT_ID);
        jdbcTemplate.update("""
                INSERT INTO resume_education (
                    id, resume_id, school_name, major_name, degree,
                    start_month, end_month, is_current, description, sort_order
                ) VALUES (
                    89721, ?, '研途大学', '软件工程', '本科',
                    '2021-09', '2025-06', FALSE, 'TASK-0039 固定教育数据', 0
                )
                ON DUPLICATE KEY UPDATE description = VALUES(description)
                """, RESUME_ID);
        jdbcTemplate.update("""
                INSERT INTO resume_experience (
                    id, resume_id, company_name, position, employment_type,
                    start_month, end_month, is_current, description, sort_order
                ) VALUES (
                    89731, ?, '研途科技', 'Java 实习生', 'INTERNSHIP',
                    '2024-07', '2024-12', FALSE,
                    '完成 Spring Boot 与 MySQL 功能开发。', 0
                )
                ON DUPLICATE KEY UPDATE description = VALUES(description)
                """, RESUME_ID);
        jdbcTemplate.update("""
                INSERT INTO resume_skill (
                    id, resume_id, skill_name, sort_order
                ) VALUES (89741, ?, 'Java', 0)
                ON DUPLICATE KEY UPDATE skill_name = VALUES(skill_name)
                """, RESUME_ID);
    }

    @Test
    void persistsEncryptedConfigAndRunsDiagnosisRecommendationAndTestCall() {
        configService.save(
                "bailian",
                MODEL,
                baseUrl,
                API_KEY,
                true
        );
        try {
            String cipherText = jdbcTemplate.queryForObject(
                    """
                    SELECT api_key_ciphertext
                    FROM ai_model_config
                    WHERE provider = 'bailian' AND model_name = ?
                    """,
                    String.class,
                    MODEL
            );
            assertThat(cipherText)
                    .startsWith("v1:")
                    .doesNotContain(API_KEY);

            AiViews.TestResult testResult = configService.test(
                    "bailian",
                    MODEL,
                    "连接测试"
            );
            assertThat(testResult.result()).contains("综合评分");

            AiViews.Diagnosis diagnosis = careerAiService
                    .diagnose(APPLICANT_ID, RESUME_ID)
                    .join();
            assertThat(diagnosis.markdown()).contains("88 分");

            assertThatThrownBy(() -> careerAiService
                    .diagnose(APPLICANT_ID + 1, RESUME_ID))
                    .isInstanceOf(ResumeException.class);
        }
        finally {
            configService.save(
                    "bailian",
                    MODEL,
                    baseUrl,
                    null,
                    false
            );
        }

        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM ai_model_config
                WHERE provider = 'bailian'
                  AND model_name = ?
                  AND api_key_ciphertext IS NOT NULL
                  AND enabled = FALSE
                """,
                Integer.class,
                MODEL
        )).isOne();
    }
}
