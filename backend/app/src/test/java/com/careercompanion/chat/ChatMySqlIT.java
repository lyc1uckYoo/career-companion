package com.careercompanion.chat;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.chat.application.ChatService;
import com.careercompanion.recruitment.chat.application.ChatViews;
import com.careercompanion.recruitment.chat.web.ChatRequests;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("identity")
@Transactional
@EnabledIfEnvironmentVariable(
        named = "CAREERCOMPANION_RUN_MYSQL_IT",
        matches = "true"
)
class ChatMySqlIT {

    private static final long APPLICANT_ID = 89901L;
    private static final long COMPANY_ID = 89911L;
    private static final long ENTERPRISE_ID = 89921L;
    private static final long JOB_ID = 89931L;
    private static final long APPLICATION_ID = 89941L;
    private static final String BCRYPT =
            "$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS";

    private static final AuthenticatedPrincipal APPLICANT =
            new AuthenticatedPrincipal(
                    APPLICANT_ID,
                    PrincipalType.USER,
                    "chat-applicant",
                    List.of("USER")
            );
    private static final AuthenticatedPrincipal ENTERPRISE =
            new AuthenticatedPrincipal(
                    ENTERPRISE_ID,
                    PrincipalType.ENTERPRISE,
                    "chat-enterprise",
                    List.of("ENTERPRISE")
            );

    @Autowired
    private ChatService service;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedRecruitmentRelationship() {
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname,
                     status)
                VALUES
                    (89901, 'chat-mysql-applicant', ?, 'BCRYPT',
                     '聊天集成求职者', 'ACTIVE')
                """,
                BCRYPT);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status,
                     submitted_at)
                VALUES
                    (89911, '聊天集成测试企业', '互联网', '杭州', 3,
                     'APPROVED', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm,
                     company_id, status)
                VALUES
                    (89921, 'chat-mysql-enterprise', ?, 'BCRYPT',
                     89911, 'ACTIVE')
                """,
                BCRYPT);
        jdbcTemplate.update("""
                INSERT INTO job_position
                    (id, company_id, title, employment_type, city,
                     salary_min, salary_max, experience_level, education_level,
                     description, requirements, lifecycle_status, version,
                     content_version, submitted_content_version,
                     approved_content_version, submitted_at, published_at,
                     expires_at)
                VALUES
                    (89931, 89911, '聊天持久化测试职位', 'FULL_TIME', '杭州',
                     10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
                     '用于验证私聊消息的数据库持久化。',
                     '熟悉 Java、Spring Boot 和 MySQL。',
                     'PUBLISHED', 1, 0, 0, 0,
                     '2026-01-01 00:00:00.000',
                     '2026-01-02 00:00:00.000',
                     '2099-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO job_application
                    (id, applicant_id, company_id, job_id, source_resume_id,
                     source_resume_version, job_content_version,
                     job_title_snapshot, company_name_snapshot, status,
                     version, idempotency_key, submission_request_hash,
                     submitted_at, updated_at)
                VALUES
                    (89941, 89901, 89911, 89931, NULL, 0, 0,
                     '聊天持久化测试职位', '聊天集成测试企业', 'SUBMITTED', 0,
                     'chat-mysql-application',
                     SHA2('chat-mysql-application', 256),
                     '2026-01-03 00:00:00.000',
                     '2026-01-03 00:00:00.000')
                """);
    }

    @Test
    void persistsIdempotentMessageUnreadReadAndPerSideDeletion() {
        assertThat(service.contacts(APPLICANT))
                .extracting(ChatViews.Contact::targetId)
                .containsExactly(ENTERPRISE_ID);

        ChatViews.Message created = service.send(
                APPLICANT,
                new ChatRequests.Send(
                        "chat-client-0001",
                        PrincipalType.ENTERPRISE,
                        ENTERPRISE_ID,
                        "  已写入 MySQL 的消息  "
                )
        );
        ChatViews.Message replay = service.send(
                APPLICANT,
                new ChatRequests.Send(
                        "chat-client-0001",
                        PrincipalType.ENTERPRISE,
                        ENTERPRISE_ID,
                        "已写入 MySQL 的消息"
                )
        );

        assertThat(replay.id()).isEqualTo(created.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM private_message WHERE id = ?",
                Integer.class,
                created.id()
        )).isOne();
        assertThat(service.unread(ENTERPRISE).count()).isOne();
        assertThat(service.messages(
                ENTERPRISE,
                PrincipalType.USER,
                APPLICANT_ID,
                1,
                20
        ).items()).extracting(ChatViews.Message::content)
                .containsExactly("已写入 MySQL 的消息");

        service.read(ENTERPRISE, PrincipalType.USER, APPLICANT_ID);
        assertThat(service.unread(ENTERPRISE).count()).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT read_at IS NOT NULL FROM private_message WHERE id = ?",
                Boolean.class,
                created.id()
        )).isTrue();

        service.delete(APPLICANT, created.id());
        assertThat(service.messages(
                APPLICANT,
                PrincipalType.ENTERPRISE,
                ENTERPRISE_ID,
                1,
                20
        ).items()).isEmpty();
        assertThat(service.messages(
                ENTERPRISE,
                PrincipalType.USER,
                APPLICANT_ID,
                1,
                20
        ).items()).hasSize(1);

        service.delete(ENTERPRISE, created.id());
        assertThat(service.messages(
                ENTERPRISE,
                PrincipalType.USER,
                APPLICANT_ID,
                1,
                20
        ).items()).isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT sender_deleted_at IS NOT NULL
                       AND receiver_deleted_at IS NOT NULL
                FROM private_message
                WHERE id = ?
                """,
                Boolean.class,
                created.id()
        )).isTrue();
    }

    @Test
    void rejectsChatWithoutPersistedRecruitmentRelationship() {
        assertThatThrownBy(() -> service.send(
                APPLICANT,
                new ChatRequests.Send(
                        "chat-client-0002",
                        PrincipalType.ENTERPRISE,
                        99999,
                        "无投递关系"
                )
        )).isInstanceOf(RuntimeException.class);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM private_message",
                Integer.class
        )).isZero();
    }
}
