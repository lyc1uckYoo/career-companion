package com.careercompanion.job;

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
@EnabledIfEnvironmentVariable(named = "CAREERCOMPANION_RUN_MYSQL_IT", matches = "true")
class JobPositionSchemaMySqlIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedAggregate() {
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (84901, 'job-schema-admin',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', '职位结构管理员', 'ADMIN', 'ACTIVE')
                """);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status, submitted_at)
                VALUES
                    (84911, '职位结构集成测试企业', '互联网', '杭州', 3,
                     'APPROVED', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (84921, 'job-schema-owner',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', 84911, 'ACTIVE')
                """);
        jdbcTemplate.update("""
                INSERT INTO job_position
                    (id, company_id, title, employment_type, city,
                     salary_min, salary_max, experience_level, education_level,
                     description, requirements, lifecycle_status)
                VALUES
                    (84931, 84911, '职位结构集成测试', 'FULL_TIME', '杭州',
                     10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
                     '用于验证职位结构、标签和不可变事件。',
                     '熟悉Java、数据库和自动化测试。',
                     'DRAFT')
                """);
    }

    @Test
    void exposesExpectedSchemaAndRejectsInvalidStateOrTags() {
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN (
                      'job_position',
                      'job_position_tag',
                      'job_event_record'
                  )
                """,
                Integer.class
        )).isEqualTo(3);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO job_position
                    (id, company_id, title, employment_type, city,
                     salary_min, salary_max, experience_level, education_level,
                     description, requirements, lifecycle_status, version,
                     content_version, approved_content_version, published_at)
                VALUES
                    (84932, 84911, '错误发布版本职位', 'FULL_TIME', '杭州',
                     10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
                     '错误发布版本必须被数据库结构拒绝。',
                     '熟悉Java、数据库和自动化测试。',
                     'PUBLISHED', 1, 1, 0, '2026-01-01 01:00:00.000')
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO job_position
                    (id, company_id, title, employment_type, city,
                     salary_min, salary_max, experience_level, education_level,
                     description, requirements, lifecycle_status, version,
                     content_version, approved_content_version, published_at,
                     offline_at)
                VALUES
                    (84933, 84911, '错误下线版本职位', 'FULL_TIME', '杭州',
                     10000, 20000, 'FRESH_GRADUATE', 'BACHELOR',
                     '错误下线版本必须被数据库结构拒绝。',
                     '熟悉Java、数据库和自动化测试。',
                     'OFFLINE', 2, 1, 0, '2026-01-01 01:00:00.000',
                     '2026-01-02 01:00:00.000')
                """))
                .isInstanceOf(DataAccessException.class);

        jdbcTemplate.update("""
                INSERT INTO job_position_tag
                    (job_id, normalized_value, display_value, sort_order)
                VALUES
                    (84931, 'java', 'Java', 0)
                """);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO job_position_tag
                    (job_id, normalized_value, display_value, sort_order)
                VALUES
                    (84931, 'java', 'JAVA', 1)
                """))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO job_position_tag
                    (job_id, normalized_value, display_value, sort_order)
                VALUES
                    (84931, 'mysql', 'MySQL', 10)
                """))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO job_position_tag
                    (job_id, normalized_value, display_value, sort_order)
                VALUES
                    (84931, 'Java', 'Java', 1)
                """))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void enforcesEventShapeAndImmutability() {
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO job_event_record
                    (id, job_id, event_type, before_status, after_status,
                     job_version_before, job_version_after, content_version,
                     reason, operator_principal_type, operator_principal_id,
                     trace_id, occurred_at)
                VALUES
                    (84941, 84931, 'APPROVE', 'DRAFT', 'PUBLISHED',
                     0, 1, 0, NULL, 'ADMIN', 84901,
                     'it-invalid-transition', '2026-01-01 01:00:00.000')
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO job_event_record
                    (id, job_id, event_type, before_status, after_status,
                     job_version_before, job_version_after, content_version,
                     reason, operator_principal_type, operator_principal_id,
                     trace_id, occurred_at)
                VALUES
                    (84943, 84931, 'CREATE', NULL, 'DRAFT',
                     NULL, 0, 0, NULL, 'ADMIN', 84901,
                     'it-invalid-actor', '2026-01-01 00:00:00.000')
                """))
                .isInstanceOf(DataAccessException.class);

        jdbcTemplate.update("""
                INSERT INTO job_event_record
                    (id, job_id, event_type, before_status, after_status,
                     job_version_before, job_version_after, content_version,
                     reason, operator_principal_type, operator_principal_id,
                     trace_id, occurred_at)
                VALUES
                    (84942, 84931, 'CREATE', NULL, 'DRAFT',
                     NULL, 0, 0, NULL, 'ENTERPRISE', 84921,
                     'it-valid-create', '2026-01-01 00:00:00.000')
                """);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE job_event_record SET reason = ? WHERE id = ?",
                "试图修改",
                84942
        )).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM job_event_record WHERE id = ?",
                84942
        )).isInstanceOf(DataAccessException.class);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM job_event_record WHERE id = 84942",
                Integer.class
        )).isOne();
    }
}
