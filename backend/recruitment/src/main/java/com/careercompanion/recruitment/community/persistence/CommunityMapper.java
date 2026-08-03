package com.careercompanion.recruitment.community.persistence;

import com.careercompanion.recruitment.community.application.CommunityViews;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

@Mapper
public interface CommunityMapper {

    String SUMMARY_COLUMNS = """
            p.id, p.author_id, a.nickname author_name,
            a.avatar_url author_avatar_url, p.category_id, p.title,
            p.summary, p.tags, p.view_count, p.like_count,
            p.comment_count, p.favorite_count, p.is_hot hot,
            p.is_featured featured,
            EXISTS(
                SELECT 1 FROM community_post_like l
                WHERE l.post_id = p.id AND l.user_id = #{viewerId}
                  AND l.active = TRUE
            ) liked,
            EXISTS(
                SELECT 1 FROM community_post_favorite f
                WHERE f.post_id = p.id AND f.user_id = #{viewerId}
                  AND f.active = TRUE
            ) favorited,
            EXISTS(
                SELECT 1 FROM user_follow uf
                WHERE uf.follower_id = #{viewerId}
                  AND uf.followee_id = p.author_id AND uf.active = TRUE
            ) following_author,
            p.published_at, p.updated_at
            """;

    @Select({
            "<script>",
            "SELECT", SUMMARY_COLUMNS,
            "FROM community_post p",
            "JOIN applicant_account a ON a.id = p.author_id AND a.status = 'ACTIVE'",
            "WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL",
            "<if test='categoryId != null'>AND p.category_id = #{categoryId}</if>",
            "<if test='keyword != null'>",
            "AND (p.title LIKE CONCAT('%', #{keyword}, '%')",
            "OR p.summary LIKE CONCAT('%', #{keyword}, '%')",
            "OR p.content LIKE CONCAT('%', #{keyword}, '%'))",
            "</if>",
            "<if test='tag != null'>",
            "AND FIND_IN_SET(#{tag}, REPLACE(p.tags, ' ', '')) &gt; 0",
            "</if>",
            "<choose>",
            "<when test='sort == \"HOT\"'>",
            "AND p.is_hot = TRUE ORDER BY p.view_count DESC, p.published_at DESC, p.id DESC",
            "</when>",
            "<when test='sort == \"FEATURED\"'>",
            "AND p.is_featured = TRUE ORDER BY p.like_count DESC, p.comment_count DESC, p.id DESC",
            "</when>",
            "<when test='sort == \"NEWEST\"'>",
            "ORDER BY p.published_at DESC, p.id DESC",
            "</when>",
            "<otherwise>",
            "ORDER BY (p.view_count + p.like_count * 3 + p.comment_count * 3 + p.favorite_count * 2) DESC, p.id DESC",
            "</otherwise>",
            "</choose>",
            "LIMIT #{size} OFFSET #{offset}",
            "</script>"
    })
    List<CommunityViews.PostSummary> findPosts(
            @Param("viewerId") Long viewerId,
            @Param("categoryId") Integer categoryId,
            @Param("keyword") String keyword,
            @Param("tag") String tag,
            @Param("sort") String sort,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select({
            "<script>",
            "SELECT COUNT(*) FROM community_post p",
            "WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL",
            "<if test='categoryId != null'>AND p.category_id = #{categoryId}</if>",
            "<if test='keyword != null'>",
            "AND (p.title LIKE CONCAT('%', #{keyword}, '%')",
            "OR p.summary LIKE CONCAT('%', #{keyword}, '%')",
            "OR p.content LIKE CONCAT('%', #{keyword}, '%'))",
            "</if>",
            "<if test='tag != null'>",
            "AND FIND_IN_SET(#{tag}, REPLACE(p.tags, ' ', '')) &gt; 0",
            "</if>",
            "<if test='sort == \"HOT\"'>AND p.is_hot = TRUE</if>",
            "<if test='sort == \"FEATURED\"'>AND p.is_featured = TRUE</if>",
            "</script>"
    })
    long countPosts(
            @Param("categoryId") Integer categoryId,
            @Param("keyword") String keyword,
            @Param("tag") String tag,
            @Param("sort") String sort
    );

    @Select("""
            SELECT p.id, p.author_id, a.nickname author_name,
                   a.avatar_url author_avatar_url, p.category_id, p.title,
                   p.summary, p.tags, p.content, p.view_count, p.like_count,
                   p.comment_count, p.favorite_count, p.is_hot hot,
                   p.is_featured featured,
                   EXISTS(
                       SELECT 1 FROM community_post_like l
                       WHERE l.post_id = p.id AND l.user_id = #{viewerId}
                         AND l.active = TRUE
                   ) liked,
                   EXISTS(
                       SELECT 1 FROM community_post_favorite f
                       WHERE f.post_id = p.id AND f.user_id = #{viewerId}
                         AND f.active = TRUE
                   ) favorited,
                   EXISTS(
                       SELECT 1 FROM user_follow uf
                       WHERE uf.follower_id = #{viewerId}
                         AND uf.followee_id = p.author_id AND uf.active = TRUE
                   ) following_author,
                   p.published_at, p.updated_at
            FROM community_post p
            JOIN applicant_account a ON a.id = p.author_id AND a.status = 'ACTIVE'
            WHERE p.id = #{postId}
              AND p.status = 'PUBLISHED'
              AND p.deleted_at IS NULL
            """)
    CommunityViews.PostDetail findPost(
            @Param("postId") long postId,
            @Param("viewerId") Long viewerId
    );

    @Select("""
            SELECT id, category_id, title, summary, tags, content, status,
                   published_at, updated_at
            FROM community_post
            WHERE id = #{postId}
              AND author_id = #{authorId}
              AND deleted_at IS NULL
            """)
    CommunityViews.EditablePost findOwnedPost(
            @Param("postId") long postId,
            @Param("authorId") long authorId
    );

    @Select("""
            SELECT id, category_id, title, summary, tags, content, status,
                   published_at, updated_at
            FROM community_post
            WHERE author_id = #{authorId}
              AND deleted_at IS NULL
              AND (#{status} IS NULL OR status = #{status})
            ORDER BY updated_at DESC, id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<CommunityViews.EditablePost> findOwnedPosts(
            @Param("authorId") long authorId,
            @Param("status") String status,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select("""
            SELECT COUNT(*)
            FROM community_post
            WHERE author_id = #{authorId}
              AND deleted_at IS NULL
              AND (#{status} IS NULL OR status = #{status})
            """)
    long countOwnedPosts(
            @Param("authorId") long authorId,
            @Param("status") String status
    );

    @Insert("""
            INSERT INTO community_post (
                author_id, category_id, title, summary, tags, content,
                status, published_at
            ) VALUES (
                #{authorId}, #{categoryId}, #{title}, #{summary}, #{tags},
                #{content}, #{status},
                CASE WHEN #{status} = 'PUBLISHED' THEN CURRENT_TIMESTAMP(3) ELSE NULL END
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPost(PostWrite row);

    @Update("""
            UPDATE community_post
            SET category_id = #{categoryId},
                title = #{title},
                summary = #{summary},
                tags = #{tags},
                content = #{content},
                status = #{status},
                published_at = CASE
                    WHEN #{status} = 'PUBLISHED'
                    THEN COALESCE(published_at, CURRENT_TIMESTAMP(3))
                    ELSE NULL
                END
            WHERE id = #{id}
              AND author_id = #{authorId}
              AND deleted_at IS NULL
            """)
    int updatePost(PostWrite row);

    @Update("""
            UPDATE community_post
            SET deleted_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{postId}
              AND author_id = #{authorId}
              AND deleted_at IS NULL
            """)
    int deleteOwnedPost(
            @Param("postId") long postId,
            @Param("authorId") long authorId
    );

    @Update("""
            UPDATE community_post
            SET view_count = view_count + 1
            WHERE id = #{postId}
              AND status = 'PUBLISHED'
              AND deleted_at IS NULL
            """)
    int increaseViewCount(@Param("postId") long postId);

    @Insert("""
            INSERT INTO community_post_view_history (user_id, post_id, viewed_at)
            VALUES (#{userId}, #{postId}, CURRENT_TIMESTAMP(3))
            ON DUPLICATE KEY UPDATE viewed_at = VALUES(viewed_at)
            """)
    int recordView(@Param("userId") long userId, @Param("postId") long postId);

    @Select("""
            SELECT category_id, COUNT(*) post_count
            FROM community_post
            WHERE status = 'PUBLISHED' AND deleted_at IS NULL
            GROUP BY category_id
            ORDER BY category_id
            """)
    List<CommunityViews.CategoryCount> categoryCounts();

    @Select("""
            SELECT tags
            FROM community_post
            WHERE status = 'PUBLISHED'
              AND deleted_at IS NULL
              AND tags IS NOT NULL
              AND tags <> ''
            ORDER BY published_at DESC
            LIMIT 500
            """)
    List<String> recentTagValues();

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM community_post
                 WHERE status = 'PUBLISHED' AND deleted_at IS NULL) post_count,
                (SELECT COUNT(*) FROM community_comment WHERE deleted_at IS NULL)
                    + (SELECT COUNT(*) FROM community_post_like WHERE active = TRUE)
                    + (SELECT COUNT(*) FROM community_post_favorite WHERE active = TRUE)
                    interaction_count,
                (SELECT COUNT(DISTINCT author_id) FROM community_post
                 WHERE status = 'PUBLISHED' AND deleted_at IS NULL
                   AND published_at >= CURRENT_TIMESTAMP - INTERVAL 30 DAY)
                    active_user_count
            """)
    CommunityViews.Stats stats();

    @Select("""
            SELECT c.id, c.post_id, c.author_id, a.nickname author_name,
                   a.avatar_url author_avatar_url, c.parent_id, c.content,
                   c.created_at
            FROM community_comment c
            JOIN applicant_account a ON a.id = c.author_id
            WHERE c.post_id = #{postId} AND c.deleted_at IS NULL
            ORDER BY c.created_at, c.id
            LIMIT #{size} OFFSET #{offset}
            """)
    List<CommunityViews.Comment> findComments(
            @Param("postId") long postId,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select("""
            SELECT COUNT(*) FROM community_comment
            WHERE post_id = #{postId} AND deleted_at IS NULL
            """)
    long countComments(@Param("postId") long postId);

    @Select("""
            SELECT author_id, title
            FROM community_post
            WHERE id = #{postId}
              AND status = 'PUBLISHED'
              AND deleted_at IS NULL
            """)
    PostOwner findPublishedOwner(@Param("postId") long postId);

    @Select("""
            SELECT COUNT(*)
            FROM community_comment
            WHERE id = #{parentId}
              AND post_id = #{postId}
              AND deleted_at IS NULL
            """)
    long countValidParent(
            @Param("parentId") long parentId,
            @Param("postId") long postId
    );

    @Insert("""
            INSERT INTO community_comment (post_id, author_id, parent_id, content)
            VALUES (#{postId}, #{authorId}, #{parentId}, #{content})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertComment(CommentWrite row);

    @Update("""
            UPDATE community_post
            SET comment_count = comment_count + 1
            WHERE id = #{postId}
            """)
    int increaseCommentCount(@Param("postId") long postId);

    @Insert("""
            INSERT INTO community_post_like
                (post_id, user_id, active, created_at, updated_at)
            VALUES
                (#{postId}, #{userId}, TRUE, CURRENT_TIMESTAMP(3), CURRENT_TIMESTAMP(3))
            ON DUPLICATE KEY UPDATE
                updated_at = IF(active, updated_at, VALUES(updated_at)),
                active = TRUE,
                id = LAST_INSERT_ID(id)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int activateLike(InteractionWrite row);

    @Select("""
            SELECT COUNT(*) FROM community_post_like
            WHERE post_id = #{postId} AND user_id = #{userId} AND active = TRUE
            """)
    long countActiveLike(
            @Param("postId") long postId,
            @Param("userId") long userId
    );

    @Update("""
            UPDATE community_post_like
            SET active = FALSE
            WHERE post_id = #{postId} AND user_id = #{userId} AND active = TRUE
            """)
    int deactivateLike(@Param("postId") long postId, @Param("userId") long userId);

    @Update("""
            UPDATE community_post
            SET like_count = GREATEST(0, like_count + #{delta})
            WHERE id = #{postId}
            """)
    int changeLikeCount(@Param("postId") long postId, @Param("delta") int delta);

    @Insert("""
            INSERT INTO community_post_favorite
                (post_id, user_id, active, created_at, updated_at)
            VALUES
                (#{postId}, #{userId}, TRUE, CURRENT_TIMESTAMP(3), CURRENT_TIMESTAMP(3))
            ON DUPLICATE KEY UPDATE
                updated_at = IF(active, updated_at, VALUES(updated_at)),
                active = TRUE,
                id = LAST_INSERT_ID(id)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int activateFavorite(InteractionWrite row);

    @Select("""
            SELECT COUNT(*) FROM community_post_favorite
            WHERE post_id = #{postId} AND user_id = #{userId} AND active = TRUE
            """)
    long countActiveFavorite(
            @Param("postId") long postId,
            @Param("userId") long userId
    );

    @Update("""
            UPDATE community_post_favorite
            SET active = FALSE
            WHERE post_id = #{postId} AND user_id = #{userId} AND active = TRUE
            """)
    int deactivateFavorite(@Param("postId") long postId, @Param("userId") long userId);

    @Update("""
            UPDATE community_post
            SET favorite_count = GREATEST(0, favorite_count + #{delta})
            WHERE id = #{postId}
            """)
    int changeFavoriteCount(@Param("postId") long postId, @Param("delta") int delta);

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM community_post
                 WHERE author_id = #{userId} AND status = 'PUBLISHED'
                   AND deleted_at IS NULL) published_posts,
                (SELECT COUNT(*) FROM community_post
                 WHERE author_id = #{userId} AND status = 'DRAFT'
                   AND deleted_at IS NULL) drafts,
                (SELECT COUNT(*) FROM community_post_favorite
                 WHERE user_id = #{userId} AND active = TRUE) favorites,
                (SELECT COUNT(*) FROM user_follow
                 WHERE follower_id = #{userId} AND active = TRUE) following,
                (SELECT COUNT(*) FROM user_follow
                 WHERE followee_id = #{userId} AND active = TRUE) followers,
                (SELECT COALESCE(SUM(like_count), 0) FROM community_post
                 WHERE author_id = #{userId} AND deleted_at IS NULL) total_likes,
                (SELECT COUNT(*) FROM notification
                 WHERE recipient_type = 'USER' AND recipient_id = #{userId}
                   AND category = 'COMMUNITY' AND read_at IS NULL
                   AND archived_at IS NULL AND withdrawn_at IS NULL)
                    unread_community_notifications
            """)
    CommunityViews.CenterStats centerStats(@Param("userId") long userId);

    @Select("""
            SELECT
            """ + SUMMARY_COLUMNS + """
            FROM community_post_favorite f
            JOIN community_post p ON p.id = f.post_id
            JOIN applicant_account a ON a.id = p.author_id
            WHERE f.user_id = #{viewerId}
              AND f.active = TRUE
              AND p.status = 'PUBLISHED'
              AND p.deleted_at IS NULL
            ORDER BY f.updated_at DESC, f.id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<CommunityViews.PostSummary> findFavorites(
            @Param("viewerId") Long viewerId,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select("""
            SELECT COUNT(*)
            FROM community_post_favorite f
            JOIN community_post p ON p.id = f.post_id
            WHERE f.user_id = #{userId}
              AND f.active = TRUE
              AND p.status = 'PUBLISHED'
              AND p.deleted_at IS NULL
            """)
    long countFavorites(@Param("userId") long userId);

    @Select("""
            SELECT
            """ + SUMMARY_COLUMNS + """
            FROM community_post_view_history h
            JOIN community_post p ON p.id = h.post_id
            JOIN applicant_account a ON a.id = p.author_id
            WHERE h.user_id = #{viewerId}
              AND p.status = 'PUBLISHED'
              AND p.deleted_at IS NULL
            ORDER BY h.viewed_at DESC, h.id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<CommunityViews.PostSummary> findHistory(
            @Param("viewerId") Long viewerId,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select("""
            SELECT COUNT(*)
            FROM community_post_view_history h
            JOIN community_post p ON p.id = h.post_id
            WHERE h.user_id = #{userId}
              AND p.status = 'PUBLISHED'
              AND p.deleted_at IS NULL
            """)
    long countHistory(@Param("userId") long userId);

    @Delete("DELETE FROM community_post_view_history WHERE user_id = #{userId}")
    int clearHistory(@Param("userId") long userId);

    @Select("""
            SELECT COUNT(*) FROM applicant_account
            WHERE id = #{userId} AND status = 'ACTIVE'
            """)
    long countActiveUser(@Param("userId") long userId);

    @Select("""
            SELECT nickname FROM applicant_account
            WHERE id = #{userId} AND status = 'ACTIVE'
            """)
    String findUserName(@Param("userId") long userId);

    @Insert("""
            INSERT INTO user_follow
                (follower_id, followee_id, active, created_at, updated_at)
            VALUES
                (#{userId}, #{targetId}, TRUE, CURRENT_TIMESTAMP(3), CURRENT_TIMESTAMP(3))
            ON DUPLICATE KEY UPDATE
                updated_at = IF(active, updated_at, VALUES(updated_at)),
                active = TRUE,
                id = LAST_INSERT_ID(id)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int activateFollow(FollowWrite row);

    @Select("""
            SELECT COUNT(*) FROM user_follow
            WHERE follower_id = #{userId}
              AND followee_id = #{targetId}
              AND active = TRUE
            """)
    long countActiveFollow(
            @Param("userId") long userId,
            @Param("targetId") long targetId
    );

    @Update("""
            UPDATE user_follow
            SET active = FALSE
            WHERE follower_id = #{userId}
              AND followee_id = #{targetId}
              AND active = TRUE
            """)
    int deactivateFollow(@Param("userId") long userId, @Param("targetId") long targetId);

    @Select("""
            SELECT a.id user_id, a.nickname, a.avatar_url,
                   (SELECT COUNT(*) FROM community_post p
                    WHERE p.author_id = a.id AND p.status = 'PUBLISHED'
                      AND p.deleted_at IS NULL) published_post_count,
                   (SELECT COUNT(*) FROM user_follow followers
                    WHERE followers.followee_id = a.id AND followers.active = TRUE)
                        follower_count,
                   TRUE followed_by_current_user,
                   uf.updated_at followed_at
            FROM user_follow uf
            JOIN applicant_account a ON a.id = uf.followee_id AND a.status = 'ACTIVE'
            WHERE uf.follower_id = #{userId} AND uf.active = TRUE
            ORDER BY uf.updated_at DESC, uf.id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<CommunityViews.UserBrief> findFollowing(
            @Param("userId") long userId,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select("""
            SELECT COUNT(*) FROM user_follow
            WHERE follower_id = #{userId} AND active = TRUE
            """)
    long countFollowing(@Param("userId") long userId);

    @Select("""
            SELECT a.id user_id, a.nickname, a.avatar_url,
                   (SELECT COUNT(*) FROM community_post p
                    WHERE p.author_id = a.id AND p.status = 'PUBLISHED'
                      AND p.deleted_at IS NULL) published_post_count,
                   (SELECT COUNT(*) FROM user_follow all_followers
                    WHERE all_followers.followee_id = a.id
                      AND all_followers.active = TRUE) follower_count,
                   EXISTS(
                       SELECT 1 FROM user_follow mine
                       WHERE mine.follower_id = #{userId}
                         AND mine.followee_id = a.id AND mine.active = TRUE
                   ) followed_by_current_user,
                   uf.updated_at followed_at
            FROM user_follow uf
            JOIN applicant_account a ON a.id = uf.follower_id AND a.status = 'ACTIVE'
            WHERE uf.followee_id = #{userId} AND uf.active = TRUE
            ORDER BY uf.updated_at DESC, uf.id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<CommunityViews.UserBrief> findFollowers(
            @Param("userId") long userId,
            @Param("size") int size,
            @Param("offset") int offset
    );

    @Select("""
            SELECT COUNT(*) FROM user_follow
            WHERE followee_id = #{userId} AND active = TRUE
            """)
    long countFollowers(@Param("userId") long userId);

    @Update("""
            UPDATE community_post p
            LEFT JOIN (
                SELECT id
                FROM community_post
                WHERE status = 'PUBLISHED' AND deleted_at IS NULL
                ORDER BY (view_count * 0.50 + like_count * 0.17
                    + comment_count * 0.17 + favorite_count * 0.16) DESC,
                    id DESC
                LIMIT 20
            ) ranked ON ranked.id = p.id
            SET p.is_hot = (ranked.id IS NOT NULL)
            WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL
            """)
    int refreshHotRanks();

    @Update("""
            UPDATE community_post p
            LEFT JOIN (
                SELECT id
                FROM community_post
                WHERE status = 'PUBLISHED' AND deleted_at IS NULL
                ORDER BY (view_count * 0.10 + like_count * 0.30
                    + comment_count * 0.30 + favorite_count * 0.30) DESC,
                    id DESC
                LIMIT 20
            ) ranked ON ranked.id = p.id
            SET p.is_featured = (ranked.id IS NOT NULL)
            WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL
            """)
    int refreshFeaturedRanks();

    @Update("""
            UPDATE community_post p
            SET p.like_count = (
                    SELECT COUNT(*) FROM community_post_like l
                    WHERE l.post_id = p.id AND l.active = TRUE
                ),
                p.comment_count = (
                    SELECT COUNT(*) FROM community_comment c
                    WHERE c.post_id = p.id AND c.deleted_at IS NULL
                ),
                p.favorite_count = (
                    SELECT COUNT(*) FROM community_post_favorite f
                    WHERE f.post_id = p.id AND f.active = TRUE
                )
            WHERE p.deleted_at IS NULL
            """)
    int reconcileInteractionCounts();

    final class PostWrite {
        private Long id;
        private final long authorId;
        private final int categoryId;
        private final String title;
        private final String summary;
        private final String tags;
        private final String content;
        private final String status;

        public PostWrite(Long id, long authorId, int categoryId, String title,
                         String summary, String tags, String content, String status) {
            this.id = id;
            this.authorId = authorId;
            this.categoryId = categoryId;
            this.title = title;
            this.summary = summary;
            this.tags = tags;
            this.content = content;
            this.status = status;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public long getAuthorId() { return authorId; }
        public int getCategoryId() { return categoryId; }
        public String getTitle() { return title; }
        public String getSummary() { return summary; }
        public String getTags() { return tags; }
        public String getContent() { return content; }
        public String getStatus() { return status; }
    }

    final class CommentWrite {
        private Long id;
        private final long postId;
        private final long authorId;
        private final Long parentId;
        private final String content;

        public CommentWrite(long postId, long authorId, Long parentId, String content) {
            this.postId = postId;
            this.authorId = authorId;
            this.parentId = parentId;
            this.content = content;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public long getPostId() { return postId; }
        public long getAuthorId() { return authorId; }
        public Long getParentId() { return parentId; }
        public String getContent() { return content; }
    }

    final class InteractionWrite {
        private Long id;
        private final long postId;
        private final long userId;

        public InteractionWrite(long postId, long userId) {
            this.postId = postId;
            this.userId = userId;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public long getPostId() { return postId; }
        public long getUserId() { return userId; }
    }

    final class FollowWrite {
        private Long id;
        private final long userId;
        private final long targetId;

        public FollowWrite(long userId, long targetId) {
            this.userId = userId;
            this.targetId = targetId;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public long getUserId() { return userId; }
        public long getTargetId() { return targetId; }
    }

    record PostOwner(long authorId, String title) {
    }
}
