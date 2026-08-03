package com.careercompanion.recruitment.community.application;

import java.time.Instant;
import java.util.List;

public final class CommunityViews {

    private CommunityViews() {
    }

    public record Page<T>(List<T> items, int page, int size, long total) {
        public Page {
            items = List.copyOf(items);
        }
    }

    public record PostSummary(
            long id,
            long authorId,
            String authorName,
            String authorAvatarUrl,
            int categoryId,
            String title,
            String summary,
            String tags,
            long viewCount,
            long likeCount,
            long commentCount,
            long favoriteCount,
            boolean hot,
            boolean featured,
            boolean liked,
            boolean favorited,
            boolean followingAuthor,
            Instant publishedAt,
            Instant updatedAt
    ) {
    }

    public record PostDetail(
            long id,
            long authorId,
            String authorName,
            String authorAvatarUrl,
            int categoryId,
            String title,
            String summary,
            String tags,
            String content,
            long viewCount,
            long likeCount,
            long commentCount,
            long favoriteCount,
            boolean hot,
            boolean featured,
            boolean liked,
            boolean favorited,
            boolean followingAuthor,
            Instant publishedAt,
            Instant updatedAt
    ) {
    }

    public record EditablePost(
            long id,
            int categoryId,
            String title,
            String summary,
            String tags,
            String content,
            String status,
            Instant publishedAt,
            Instant updatedAt
    ) {
    }

    public record Comment(
            long id,
            long postId,
            long authorId,
            String authorName,
            String authorAvatarUrl,
            Long parentId,
            String content,
            Instant createdAt
    ) {
    }

    public record CategoryCount(int categoryId, long postCount) {
    }

    public record TagCount(String tag, long postCount) {
    }

    public record Stats(long postCount, long interactionCount, long activeUserCount) {
    }

    public record CenterStats(
            long publishedPosts,
            long drafts,
            long favorites,
            long following,
            long followers,
            long totalLikes,
            long unreadCommunityNotifications
    ) {
    }

    public record UserBrief(
            long userId,
            String nickname,
            String avatarUrl,
            long publishedPostCount,
            long followerCount,
            boolean followedByCurrentUser,
            Instant followedAt
    ) {
    }

    public record InteractionState(boolean active, long count) {
    }
}
