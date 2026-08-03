package com.careercompanion.interview;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("identity")
@Transactional
@EnabledIfEnvironmentVariable(
        named = "CAREERCOMPANION_RUN_MYSQL_IT",
        matches = "true"
)
class InterviewNotificationSchemaMySqlIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedDependenciesAndScheduledInterview() {
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname,
                     phone, email, status)
                VALUES
                    (86901, 'interview-schema-user',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', '面试结构求职者', '13800008691',
                     'interview.it@example.test', 'ACTIVE')
                """);
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (86902, 'interview-schema-admin',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', '面试结构管理员', 'ADMIN', 'ACTIVE')
                """);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status,
                     submitted_at)
                VALUES
                    (86911, '面试结构集成测试企业', '互联网', '杭州', 3,
                     'APPROVED', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm,
                     company_id, status)
                VALUES
                    (86921, 'interview-schema-owner',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', 86911, 'ACTIVE')
                """);
        jdbcTemplate.update("""
                INSERT INTO job_position
                    (id, company_id, title, employment_type, city,
                     salary_min, salary_max, experience_level, education_level,
                     description, requirements, lifecycle_status, version,
                     content_version, submitted_content_version,
                     approved_content_version, submitted_at, published_at,
                     expires_at)
                VALUES
                    (86931, 86911, '面试结构集成测试职位', 'FULL_TIME', '杭州',
                     10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
                     '用于验证面试、通知和公告结构。',
                     '熟悉Java、数据库和自动化测试。',
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-01 00:00:00.000',
                     '2026-01-02 00:00:00.000',
                     '2099-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO applicant_resume
                    (id, applicant_id, title, description, status, is_default,
                     template_code, name, phone, email, target_position,
                     completeness, version)
                VALUES
                    (86941, 86901, '面试结构集成测试简历', '用于结构测试',
                     'ACTIVE', 0, 'BASIC_01', '面试结构求职者',
                     '13800008691', 'interview.it@example.test',
                     'Java工程师', 80, 0)
                """);
        jdbcTemplate.update("""
                INSERT INTO job_application
                    (id, applicant_id, company_id, job_id, source_resume_id,
                     source_resume_version, job_content_version,
                     job_title_snapshot, company_name_snapshot, status,
                     version, idempotency_key, submission_request_hash,
                     submitted_at, updated_at)
                VALUES
                    (86951, 86901, 86911, 86931, 86941, 0, 0,
                     '面试结构集成测试职位', '面试结构集成测试企业',
                     'INTERVIEW', 2, 'interview-schema-app',
                     SHA2('{"jobId":86931,"resumeId":86941}', 256),
                     '2026-01-03 00:00:00.000',
                     '2026-01-03 02:00:00.000')
                """);
        insertScheduledInterview();
    }

    @Test
    void exposesExpectedSchemaAndEnforcesSingleActiveSchedule() {
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN (
                      'interview_schedule',
                      'interview_event_record',
                      'notification',
                      'system_announcement',
                      'system_announcement_event'
                  )
                """,
                Integer.class
        )).isEqualTo(5);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.referential_constraints
                WHERE constraint_schema = DATABASE()
                  AND constraint_name IN (
                      'fk_interview_application',
                      'fk_interview_applicant',
                      'fk_interview_company',
                      'fk_interview_job',
                      'fk_interview_event_interview',
                      'fk_announcement_creator',
                      'fk_announcement_event_announcement',
                      'fk_announcement_event_actor'
                  )
                """,
                Integer.class
        )).isEqualTo(8);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO interview_schedule
                    (id, application_id, applicant_id, company_id, job_id,
                     round_no, method, scheduled_start_at, duration_minutes,
                     location_details, status, applicant_response,
                     created_at, updated_at)
                VALUES
                    (86962, 86951, 86901, 86911, 86931,
                     2, 'ONLINE', '2026-02-02 09:00:00.000', 60,
                     '重复有效排期', 'SCHEDULED', 'PENDING',
                     '2026-01-03 04:00:00.000',
                     '2026-01-03 04:00:00.000')
                """)).isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO interview_schedule
                    (id, application_id, applicant_id, company_id, job_id,
                     round_no, method, scheduled_start_at, duration_minutes,
                     location_details, status, applicant_response, terminal_at,
                     created_at, updated_at)
                VALUES
                    (86963, 86951, 86901, 86911, 86931,
                     3, 'ONLINE', '2026-02-03 09:00:00.000', 10,
                     '非法状态组合', 'COMPLETED', 'DECLINED',
                     '2026-02-03 10:00:00.000',
                     '2026-01-03 05:00:00.000',
                     '2026-02-03 10:00:00.000')
                """)).isInstanceOf(DataAccessException.class);
    }

    @Test
    void enforcesInterviewEventShapeAndImmutability() {
        insertScheduleEvent();
        jdbcTemplate.update("""
                INSERT INTO interview_event_record
                    (id, interview_id, action, before_status, after_status,
                     before_response, after_response, before_version,
                     after_version, scheduled_start_at, duration_minutes,
                     method, location_details, actor_type, actor_id,
                     occurred_at, trace_id)
                VALUES
                    (86972, 86961, 'RESCHEDULE',
                     'SCHEDULED', 'SCHEDULED', 'PENDING', 'PENDING', 0, 1,
                     '2026-02-02 09:00:00.000', 60, 'ONLINE',
                     'https://meet.example.test/it-rescheduled',
                     'ENTERPRISE', 86921,
                     '2026-01-03 04:00:00.000', 'it-interview-reschedule')
                """);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO interview_event_record
                    (id, interview_id, action, before_status, after_status,
                     before_response, after_response, before_version,
                     after_version, scheduled_start_at, duration_minutes,
                     method, location_details, actor_type, actor_id,
                     occurred_at, trace_id)
                VALUES
                    (86973, 86961, 'CONFIRM',
                     'SCHEDULED', 'SCHEDULED', 'PENDING', 'CONFIRMED', 1, 2,
                     '2026-02-02 09:00:00.000', 60, 'ONLINE',
                     'https://meet.example.test/it-rescheduled',
                     'ENTERPRISE', 86921,
                     '2026-01-03 05:00:00.000', 'it-invalid-confirm-actor')
                """)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE interview_event_record SET reason = ? WHERE id = ?",
                "试图修改",
                86972
        )).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM interview_event_record WHERE id = ?",
                86972
        )).isInstanceOf(DataAccessException.class);
    }

    @Test
    void enforcesNotificationDedupeImmutableFactsAndMonotonicState() {
        insertNotification(86981);
        insertAnnouncementAndCreateEvent();
        insertSystemNotification();
        assertThatThrownBy(() -> insertNotification(86982))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE notification SET title = ? WHERE id = ?",
                "试图修改",
                86981
        )).isInstanceOf(DataAccessException.class);

        jdbcTemplate.update("""
                UPDATE notification
                SET read_at = '2026-01-03 05:00:00.000',
                    archived_at = '2026-01-03 06:00:00.000'
                WHERE id = 86981
                """);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT read_at IS NOT NULL AND archived_at IS NOT NULL
                FROM notification
                WHERE id = 86981
                """,
                Boolean.class
        )).isTrue();
        assertThatThrownBy(() -> jdbcTemplate.update("""
                UPDATE notification
                SET read_at = '2026-01-03 07:00:00.000'
                WHERE id = 86981
                """)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                UPDATE notification
                SET archived_at = '2026-01-03 08:00:00.000'
                WHERE id = 86981
                """)).isInstanceOf(DataAccessException.class);

        jdbcTemplate.update("""
                UPDATE notification
                SET withdrawn_at = '2026-01-03 07:00:00.000'
                WHERE id = 86983
                """);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT withdrawn_at IS NOT NULL
                FROM notification
                WHERE id = 86983
                """,
                Boolean.class
        )).isTrue();
        assertThatThrownBy(() -> jdbcTemplate.update("""
                UPDATE notification
                SET withdrawn_at = '2026-01-03 08:00:00.000'
                WHERE id = 86983
                """)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM notification WHERE id = 86981"
        )).isInstanceOf(DataAccessException.class);
    }

    @Test
    void enforcesAnnouncementAudienceAuditShapeAndImmutability() {
        insertAnnouncementAndCreateEvent();

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO system_announcement
                    (id, title, content, audience_type, target_principal_id,
                     status, version, created_by, created_at, updated_at)
                VALUES
                    (86992, '非法公告', '全体公告不能携带定向主体。',
                     'ALL', 86901, 'DRAFT', 0, 86902,
                     '2026-01-03 03:00:00.000',
                     '2026-01-03 03:00:00.000')
                """)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO system_announcement_event
                    (id, announcement_id, action, before_status, after_status,
                     before_version, after_version, content_hash,
                     audience_type, target_principal_id, actor_type, actor_id,
                     occurred_at, trace_id)
                VALUES
                    (86994, 86991, 'WITHDRAW', 'DRAFT', 'WITHDRAWN',
                     0, 1, SHA2('invalid', 256),
                     'USER_ONE', 86901, 'ADMIN', 86902,
                     '2026-01-03 04:00:00.000',
                     'it-invalid-announcement-transition')
                """)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE system_announcement_event SET reason = ? WHERE id = ?",
                "试图修改",
                86993
        )).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM system_announcement_event WHERE id = ?",
                86993
        )).isInstanceOf(DataAccessException.class);
    }

    private void insertScheduledInterview() {
        jdbcTemplate.update("""
                INSERT INTO interview_schedule
                    (id, application_id, applicant_id, company_id, job_id,
                     round_no, method, scheduled_start_at, duration_minutes,
                     location_details, enterprise_note, status,
                     applicant_response, version, created_at, updated_at)
                VALUES
                    (86961, 86951, 86901, 86911, 86931,
                     1, 'ONLINE', '2026-02-01 09:00:00.000', 60,
                     'https://meet.example.test/it-interview', '结构测试',
                     'SCHEDULED', 'PENDING', 0,
                     '2026-01-03 03:00:00.000',
                     '2026-01-03 03:00:00.000')
                """);
    }

    private void insertScheduleEvent() {
        jdbcTemplate.update("""
                INSERT INTO interview_event_record
                    (id, interview_id, action, before_status, after_status,
                     before_response, after_response, before_version,
                     after_version, scheduled_start_at, duration_minutes,
                     method, location_details, enterprise_note, actor_type,
                     actor_id, occurred_at, trace_id)
                VALUES
                    (86971, 86961, 'SCHEDULE', NULL, 'SCHEDULED',
                     NULL, 'PENDING', NULL, 0,
                     '2026-02-01 09:00:00.000', 60, 'ONLINE',
                     'https://meet.example.test/it-interview', '结构测试',
                     'ENTERPRISE', 86921,
                     '2026-01-03 03:00:00.000', 'it-interview-schedule')
                """);
    }

    private void insertNotification(long id) {
        jdbcTemplate.update("""
                INSERT INTO notification
                    (id, recipient_type, recipient_id, category, type,
                     source_type, source_id, source_version, dedupe_key,
                     title, content, action_kind, action_resource_id,
                     created_at)
                VALUES
                    (?, 'USER', 86901, 'INTERVIEW',
                     'INTERVIEW_SCHEDULED', 'INTERVIEW_EVENT', 86971, 0,
                     SHA2(
                         'USER:86901:INTERVIEW_SCHEDULED:'
                         'INTERVIEW_EVENT:86971:0',
                         256
                     ),
                     '面试已安排', '面试安排已创建，请查看详情。',
                     'INTERVIEW_DETAIL', 86961,
                     '2026-01-03 04:00:00.000')
                """, id);
    }

    private void insertSystemNotification() {
        jdbcTemplate.update("""
                INSERT INTO notification
                    (id, recipient_type, recipient_id, category, type,
                     source_type, source_id, source_version, dedupe_key,
                     title, content, action_kind, action_resource_id,
                     created_at)
                VALUES
                    (86983, 'USER', 86901, 'SYSTEM',
                     'SYSTEM_ANNOUNCEMENT', 'SYSTEM_ANNOUNCEMENT', 86991, 1,
                     SHA2(
                         'USER:86901:SYSTEM_ANNOUNCEMENT:'
                         'SYSTEM_ANNOUNCEMENT:86991:1',
                         256
                     ),
                     '定向测试公告', '用于验证公告撤回状态。',
                     'NONE', NULL, '2026-01-03 04:00:00.000')
                """);
    }

    private void insertAnnouncementAndCreateEvent() {
        jdbcTemplate.update("""
                INSERT INTO system_announcement
                    (id, title, content, audience_type, target_principal_id,
                     status, version, created_by, created_at, updated_at)
                VALUES
                    (86991, '定向测试公告', '用于验证公告和不可变审计。',
                     'USER_ONE', 86901, 'DRAFT', 0, 86902,
                     '2026-01-03 03:00:00.000',
                     '2026-01-03 03:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO system_announcement_event
                    (id, announcement_id, action, before_status, after_status,
                     before_version, after_version, content_hash,
                     audience_type, target_principal_id, actor_type, actor_id,
                     occurred_at, trace_id)
                VALUES
                    (86993, 86991, 'CREATE', NULL, 'DRAFT',
                     NULL, 0,
                     SHA2(
                         '{"title":"定向测试公告",'
                         '"content":"用于验证公告和不可变审计。",'
                         '"audienceType":"USER_ONE",'
                         '"targetPrincipalId":86901}',
                         256
                     ),
                     'USER_ONE', 86901, 'ADMIN', 86902,
                     '2026-01-03 03:00:00.000',
                     'it-announcement-create')
                """);
    }
}
