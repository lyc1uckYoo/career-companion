package com.careercompanion.application;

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
class ApplicationSchemaMySqlIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedDependenciesAndApplication() {
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname,
                     phone, email, status)
                VALUES
                    (85901, 'application-schema-user',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', '投递结构求职者', '13800008591',
                     'application.it@example.test', 'ACTIVE')
                """);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status,
                     submitted_at)
                VALUES
                    (85911, '投递结构集成测试企业', '互联网', '杭州', 3,
                     'APPROVED', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm,
                     company_id, status)
                VALUES
                    (85921, 'application-schema-owner',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', 85911, 'ACTIVE')
                """);
        insertPublishedJob(85931, "投递结构集成测试职位");
        insertPublishedJob(85932, "投递幂等集成测试职位");
        jdbcTemplate.update("""
                INSERT INTO applicant_resume
                    (id, applicant_id, title, description, status, is_default,
                     template_code, name, phone, email, target_position,
                     completeness, version)
                VALUES
                    (85941, 85901, '投递结构集成测试简历', '用于结构测试',
                     'ACTIVE', 0, 'BASIC_01', '投递结构求职者',
                     '13800008591', 'application.it@example.test',
                     'Java工程师', 80, 0)
                """);
        insertApplication(85951, 85931, "it-app-85951");
    }

    @Test
    void exposesExpectedSchemaAndRejectsInvalidRootOrDuplicates() {
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN (
                      'job_application',
                      'application_resume_snapshot',
                      'application_event_record'
                  )
                """,
                Integer.class
        )).isEqualTo(3);

        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.referential_constraints
                WHERE constraint_schema = DATABASE()
                  AND constraint_name LIKE 'fk_application_%'
                """,
                Integer.class
        )).isEqualTo(6);

        assertThatThrownBy(() -> insertApplication(
                85952,
                85931,
                "it-app-85952"
        )).isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> insertApplication(
                85953,
                85932,
                "it-app-85951"
        )).isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                UPDATE job_application
                SET status = 'REJECTED', version = 1,
                    updated_at = '2026-01-03 01:00:00.000'
                WHERE id = 85951
                """
        )).isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                UPDATE job_application
                SET submission_request_hash =
                    'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA'
                WHERE id = 85951
                """
        )).isInstanceOf(DataAccessException.class);
    }

    @Test
    void preservesSnapshotWhenSourceResumeIsDeletedAndRejectsMutation() {
        insertSnapshot();
        insertSubmitEvent();

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                UPDATE application_resume_snapshot
                SET applicant_name = '试图修改'
                WHERE application_id = 85951
                """
        )).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM application_resume_snapshot WHERE application_id = ?",
                85951
        )).isInstanceOf(DataAccessException.class);

        jdbcTemplate.update("DELETE FROM applicant_resume WHERE id = 85941");

        assertThat(jdbcTemplate.queryForObject(
                "SELECT source_resume_id FROM job_application WHERE id = 85951",
                Long.class
        )).isNull();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM application_resume_snapshot
                WHERE application_id = 85951
                """,
                Integer.class
        )).isOne();
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM job_application WHERE id = ?",
                85951
        )).isInstanceOf(DataAccessException.class);
    }

    @Test
    void enforcesEventTransitionActorReasonVersionAndImmutability() {
        insertSnapshot();
        insertSubmitEvent();

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO application_event_record
                    (id, application_id, action, before_status, after_status,
                     before_version, after_version, principal_type,
                     principal_id, reason, occurred_at, trace_id)
                VALUES
                    (85962, 85951, 'START_SCREENING', 'SUBMITTED', 'SCREENING',
                     0, 1, 'USER', 85901, NULL,
                     '2026-01-03 01:00:00.000', 'it-invalid-actor')
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO application_event_record
                    (id, application_id, action, before_status, after_status,
                     before_version, after_version, principal_type,
                     principal_id, reason, occurred_at, trace_id)
                VALUES
                    (85963, 85951, 'REJECT', 'OFFER', 'REJECTED',
                     0, 1, 'ENTERPRISE', 85921, '错误拒绝路径',
                     '2026-01-03 01:00:00.000', 'it-invalid-transition')
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO application_event_record
                    (id, application_id, action, before_status, after_status,
                     before_version, after_version, principal_type,
                     principal_id, reason, occurred_at, trace_id)
                VALUES
                    (85964, 85951, 'REJECT', 'SUBMITTED', 'REJECTED',
                     0, 1, 'ENTERPRISE', 85921, 'A',
                     '2026-01-03 01:00:00.000', 'it-invalid-reason')
                """))
                .isInstanceOf(DataAccessException.class);

        jdbcTemplate.update("""
                INSERT INTO application_event_record
                    (id, application_id, action, before_status, after_status,
                     before_version, after_version, principal_type,
                     principal_id, reason, occurred_at, trace_id)
                VALUES
                    (85965, 85951, 'START_SCREENING', 'SUBMITTED', 'SCREENING',
                     0, 1, 'ENTERPRISE', 85921, NULL,
                     '2026-01-03 01:00:00.000', 'it-valid-screening')
                """);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO application_event_record
                    (id, application_id, action, before_status, after_status,
                     before_version, after_version, principal_type,
                     principal_id, reason, occurred_at, trace_id)
                VALUES
                    (85966, 85951, 'START_SCREENING', 'SUBMITTED', 'SCREENING',
                     0, 1, 'ENTERPRISE', 85921, NULL,
                     '2026-01-03 01:00:00.000', 'it-duplicate-version')
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE application_event_record SET reason = ? WHERE id = ?",
                "试图修改",
                85965
        )).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM application_event_record WHERE id = ?",
                85965
        )).isInstanceOf(DataAccessException.class);
    }

    private void insertPublishedJob(long id, String title) {
        jdbcTemplate.update(
                """
                INSERT INTO job_position
                    (id, company_id, title, employment_type, city,
                     salary_min, salary_max, experience_level, education_level,
                     description, requirements, lifecycle_status, version,
                     content_version, submitted_content_version,
                     approved_content_version, submitted_at, published_at,
                     expires_at)
                VALUES
                    (?, 85911, ?, 'FULL_TIME', '杭州',
                     10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
                     '用于验证投递数据结构和不可变事件。',
                     '熟悉Java、数据库和自动化测试。',
                     'PUBLISHED', 2, 0, 0, 0,
                     '2026-01-01 00:00:00.000',
                     '2026-01-02 00:00:00.000',
                     '2099-01-01 00:00:00.000')
                """,
                id,
                title
        );
    }

    private void insertApplication(long id, long jobId, String key) {
        jdbcTemplate.update(
                """
                INSERT INTO job_application
                    (id, applicant_id, company_id, job_id, source_resume_id,
                     source_resume_version, job_content_version,
                     job_title_snapshot, company_name_snapshot, status,
                     version, idempotency_key, submission_request_hash,
                     submitted_at, updated_at)
                VALUES
                    (?, 85901, 85911, ?, 85941, 0, 0,
                     '投递结构集成测试职位', '投递结构集成测试企业',
                     'SUBMITTED', 0, ?,
                     SHA2(CONCAT('{"jobId":', ?, ',"resumeId":85941}'), 256),
                     '2026-01-03 00:00:00.000',
                     '2026-01-03 00:00:00.000')
                """,
                id,
                jobId,
                key,
                jobId
        );
    }

    private void insertSnapshot() {
        jdbcTemplate.update("""
                INSERT INTO application_resume_snapshot
                    (application_id, schema_version, resume_title,
                     template_code, applicant_name, phone, email,
                     target_position, completeness, snapshot_json,
                     content_hash, created_at)
                VALUES
                    (85951, 1, '投递结构集成测试简历', 'BASIC_01',
                     '投递结构求职者', '13800008591',
                     'application.it@example.test', 'Java工程师', 80,
                     JSON_OBJECT(
                         'title', '投递结构集成测试简历',
                         'description', '用于结构测试',
                         'templateCode', 'BASIC_01',
                         'name', '投递结构求职者',
                         'phone', '13800008591',
                         'email', 'application.it@example.test',
                         'targetPosition', 'Java工程师',
                         'avatarUrl', NULL,
                         'completeness', 80,
                         'education', JSON_ARRAY(),
                         'experiences', JSON_ARRAY(),
                         'skills', JSON_ARRAY()
                     ),
                     SHA2('application-it-snapshot', 256),
                     '2026-01-03 00:00:00.000')
                """);
    }

    private void insertSubmitEvent() {
        jdbcTemplate.update("""
                INSERT INTO application_event_record
                    (id, application_id, action, before_status, after_status,
                     before_version, after_version, principal_type,
                     principal_id, reason, occurred_at, trace_id)
                VALUES
                    (85961, 85951, 'SUBMIT', NULL, 'SUBMITTED',
                     NULL, 0, 'USER', 85901, NULL,
                     '2026-01-03 00:00:00.000', 'it-valid-submit')
                """);
    }
}
