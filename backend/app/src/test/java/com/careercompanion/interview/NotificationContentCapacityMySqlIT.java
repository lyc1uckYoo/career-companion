package com.careercompanion.interview;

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
class NotificationContentCapacityMySqlIT {

    private static final String SUPPLEMENTARY_CHARACTER = "\uD83D\uDE00";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void exposesV008CapacityAndStoresFullBusinessAndAnnouncementSnapshots() {
        String maximumContent = SUPPLEMENTARY_CHARACTER.repeat(2000);

        assertThat(maximumContent.codePointCount(0, maximumContent.length()))
                .isEqualTo(2000);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT character_maximum_length
                FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = 'notification'
                  AND column_name = 'content'
                """,
                Integer.class
        )).isEqualTo(2000);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.check_constraints
                WHERE constraint_schema = DATABASE()
                  AND constraint_name = 'chk_notification_content'
                  AND UPPER(check_clause) LIKE '%BETWEEN 1 AND 2000%'
                """,
                Integer.class
        )).isEqualTo(1);

        insertBusinessNotification(88981, 88971, maximumContent);
        insertAnnouncementNotification(88982, 88991, maximumContent);

        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification
                WHERE id IN (88981, 88982)
                  AND CHAR_LENGTH(content) = 2000
                  AND OCTET_LENGTH(content) = 8000
                """,
                Integer.class
        )).isEqualTo(2);
    }

    @Test
    void rejectsContentBeyondTwoThousandCodePoints() {
        String oversizedContent = SUPPLEMENTARY_CHARACTER.repeat(2001);

        assertThat(oversizedContent.codePointCount(0, oversizedContent.length()))
                .isEqualTo(2001);
        assertThatThrownBy(
                () -> insertBusinessNotification(
                        88983,
                        88972,
                        oversizedContent
                )
        ).isInstanceOf(DataAccessException.class);
    }

    private void insertBusinessNotification(
            long id,
            long sourceId,
            String content
    ) {
        jdbcTemplate.update("""
                INSERT INTO notification
                    (id, recipient_type, recipient_id, category, type,
                     source_type, source_id, source_version, dedupe_key,
                     title, content, action_kind, action_resource_id,
                     created_at)
                VALUES
                    (?, 'USER', 88901, 'INTERVIEW',
                     'INTERVIEW_SCHEDULED', 'INTERVIEW_EVENT', ?, 0,
                     SHA2(
                         CONCAT(
                             'USER:88901:INTERVIEW_SCHEDULED:'
                             'INTERVIEW_EVENT:', ?, ':0'
                         ),
                         256
                     ),
                     '容量测试业务通知', ?, 'INTERVIEW_DETAIL', 88961,
                     '2026-01-03 04:00:00.000')
                """, id, sourceId, sourceId, content);
    }

    private void insertAnnouncementNotification(
            long id,
            long sourceId,
            String content
    ) {
        jdbcTemplate.update("""
                INSERT INTO notification
                    (id, recipient_type, recipient_id, category, type,
                     source_type, source_id, source_version, dedupe_key,
                     title, content, action_kind, action_resource_id,
                     created_at)
                VALUES
                    (?, 'ENTERPRISE', 88902, 'SYSTEM',
                     'SYSTEM_ANNOUNCEMENT', 'SYSTEM_ANNOUNCEMENT', ?, 1,
                     SHA2(
                         CONCAT(
                             'ENTERPRISE:88902:SYSTEM_ANNOUNCEMENT:'
                             'SYSTEM_ANNOUNCEMENT:', ?, ':1'
                         ),
                         256
                     ),
                     '容量测试系统公告', ?, 'NONE', NULL,
                     '2026-01-03 04:00:00.000')
                """, id, sourceId, sourceId, content);
    }
}
