package com.careercompanion.community;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.community.application.CommunityException;
import com.careercompanion.recruitment.community.application.CommunityService;
import com.careercompanion.recruitment.community.application.CommunityViews;
import com.careercompanion.recruitment.community.web.CommunityRequests;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("identity")
@EnabledIfEnvironmentVariable(
        named = "CAREERCOMPANION_RUN_MYSQL_IT",
        matches = "true"
)
class CommunityMySqlIT {

    private static final long AUTHOR_ID = 89801L;
    private static final long READER_ID = 89802L;
    private static final String BCRYPT =
            "$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS";
    private static final AuthenticatedPrincipal READER =
            new AuthenticatedPrincipal(
                    READER_ID,
                    PrincipalType.USER,
                    "community-reader",
                    List.of("USER")
            );

    @Autowired
    private CommunityService service;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedApplicants() {
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname,
                     status)
                VALUES
                    (?, 'community-mysql-author', ?, 'BCRYPT',
                     '社区持久化作者', 'ACTIVE')
                ON DUPLICATE KEY UPDATE
                    nickname = VALUES(nickname), status = 'ACTIVE'
                """,
                AUTHOR_ID,
                BCRYPT);
        jdbcTemplate.update("""
                INSERT INTO applicant_account
                    (id, username, password_hash, password_algorithm, nickname,
                     status)
                VALUES
                    (?, 'community-mysql-reader', ?, 'BCRYPT',
                     '社区持久化读者', 'ACTIVE')
                ON DUPLICATE KEY UPDATE
                    nickname = VALUES(nickname), status = 'ACTIVE'
                """,
                READER_ID,
                BCRYPT);
    }

    @Test
    void persistsOwnedPostsInteractionsHistoryFollowsAndNotifications() {
        long postId = service.createPost(
                AUTHOR_ID,
                post("PUBLISHED", "社区持久化验证帖")
        );
        long draftId = service.createPost(
                AUTHOR_ID,
                post("DRAFT", "社区持久化草稿")
        );

        CommunityViews.PostDetail detail = service.detail(postId, READER);
        assertThat(detail.title()).isEqualTo("社区持久化验证帖");
        assertThat(detail.viewCount()).isGreaterThanOrEqualTo(1);

        assertThat(service.setLiked(READER_ID, postId, true).count()).isOne();
        assertThat(service.setLiked(READER_ID, postId, true).count()).isOne();
        assertThat(service.setFavorited(READER_ID, postId, true).count()).isOne();
        assertThat(service.setFollowing(READER_ID, AUTHOR_ID, true).active())
                .isTrue();
        long commentId = service.comment(
                READER_ID,
                postId,
                new CommunityRequests.WriteComment(
                        null,
                        "这条评论已写入固定 MySQL。"
                )
        );

        assertThat(service.history(READER_ID, 1, 20).items())
                .extracting(CommunityViews.PostSummary::id)
                .contains(postId);
        assertThat(service.favorites(READER_ID, 1, 20).items())
                .extracting(CommunityViews.PostSummary::id)
                .contains(postId);
        assertThat(service.following(READER_ID, 1, 20).items())
                .extracting(CommunityViews.UserBrief::userId)
                .contains(AUTHOR_ID);
        assertThat(service.followers(AUTHOR_ID, 1, 20).items())
                .extracting(CommunityViews.UserBrief::userId)
                .contains(READER_ID);
        assertThat(service.centerStats(AUTHOR_ID).unreadCommunityNotifications())
                .isGreaterThanOrEqualTo(3);
        assertThat(service.ownedPosts(AUTHOR_ID, "DRAFT", 1, 20).items())
                .extracting(CommunityViews.EditablePost::id)
                .contains(draftId);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM community_comment WHERE id = ?",
                Integer.class,
                commentId
        )).isOne();
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM notification
                WHERE recipient_type = 'USER'
                  AND recipient_id = ?
                  AND category = 'COMMUNITY'
                  AND action_resource_id = ?
                """,
                Integer.class,
                AUTHOR_ID,
                postId
        )).isGreaterThanOrEqualTo(2);

        assertThatThrownBy(() -> service.updatePost(
                READER_ID,
                postId,
                post("PUBLISHED", "越权修改")
        )).isInstanceOf(CommunityException.class);
    }

    private CommunityRequests.WritePost post(String status, String title) {
        return new CommunityRequests.WritePost(
                1,
                title,
                "用于验证社区真实数据库持久化。",
                "校招,MySQL,社区",
                "这是 TASK-0038 的固定开发库验证内容，后续保留用于页面浏览。",
                status
        );
    }
}
