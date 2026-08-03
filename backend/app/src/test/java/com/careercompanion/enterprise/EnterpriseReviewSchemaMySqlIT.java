package com.careercompanion.enterprise;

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
class EnterpriseReviewSchemaMySqlIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedAggregate() {
        jdbcTemplate.update("""
                INSERT INTO admin_account
                    (id, username, password_hash, password_algorithm, nickname,
                     role_code, status)
                VALUES
                    (83901, 'enterprise-schema-admin',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', '企业结构管理员', 'ADMIN', 'ACTIVE')
                """);
        jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, industry, city, scale_code, review_status, submitted_at)
                VALUES
                    (83911, '企业结构集成测试', '互联网', '上海', 3,
                     'PENDING_REVIEW', '2026-01-01 00:00:00.000')
                """);
        jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (83921, 'enterprise-schema-owner',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', 83911, 'PENDING_REVIEW')
                """);
    }

    @Test
    void enforcesMandatoryOneToOneCompanyOwnership() {
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = 'enterprise_account'
                  AND column_name = 'company_id'
                  AND is_nullable = 'NO'
                """,
                Integer.class
        )).isOne();

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (83922, 'enterprise-schema-duplicate',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', 83911, 'PENDING_REVIEW')
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO enterprise_account
                    (id, username, password_hash, password_algorithm, company_id, status)
                VALUES
                    (83923, 'enterprise-schema-orphan',
                     '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS',
                     'BCRYPT', 83999, 'PENDING_REVIEW')
                """))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO company
                    (id, name, review_status, submitted_at)
                VALUES
                    (83912, '资料不完整企业', 'PENDING_REVIEW',
                     '2026-01-01 00:00:00.000')
                """))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void enforcesReviewDecisionShapeAndImmutability() {
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO enterprise_review_record
                    (id, company_id, submitted_profile_version, before_status,
                     after_status, decision, reason, reviewer_principal_type,
                     reviewer_principal_id, trace_id, reviewed_at)
                VALUES
                    (83931, 83911, 0, 'PENDING_REVIEW',
                     'APPROVED', 'REJECT', NULL, 'ADMIN', 83901,
                     'it-invalid-review', '2026-01-01 01:00:00.000')
                """))
                .isInstanceOf(DataAccessException.class);

        jdbcTemplate.update("""
                INSERT INTO enterprise_review_record
                    (id, company_id, submitted_profile_version, before_status,
                     after_status, decision, reason, reviewer_principal_type,
                     reviewer_principal_id, trace_id, reviewed_at)
                VALUES
                    (83932, 83911, 0, 'PENDING_REVIEW',
                     'REJECTED', 'REJECT', '请补充企业资料', 'ADMIN', 83901,
                     'it-valid-review', '2026-01-01 01:00:00.000')
                """);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE enterprise_review_record SET reason = ? WHERE id = ?",
                "试图修改",
                83932
        )).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM enterprise_review_record WHERE id = ?",
                83932
        )).isInstanceOf(DataAccessException.class);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM enterprise_review_record WHERE id = 83932",
                Integer.class
        )).isOne();
    }
}
