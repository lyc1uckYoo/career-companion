package com.careercompanion.recruitment.community.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.community.persistence.CommunityMapper;
import com.careercompanion.recruitment.community.persistence.CommunityMapper.CommentWrite;
import com.careercompanion.recruitment.community.persistence.CommunityMapper.FollowWrite;
import com.careercompanion.recruitment.community.persistence.CommunityMapper.InteractionWrite;
import com.careercompanion.recruitment.community.persistence.CommunityMapper.PostOwner;
import com.careercompanion.recruitment.community.persistence.CommunityMapper.PostWrite;
import com.careercompanion.recruitment.community.web.CommunityRequests;
import com.careercompanion.recruitment.notification.application.NotificationWriter;
import com.careercompanion.recruitment.notification.domain.NotificationType;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

@Service
@Profile("identity")
public class CommunityService {

    private final CommunityMapper mapper;
    private final NotificationWriter notifications;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final Cache<String, String> localCache = Caffeine.newBuilder()
            .maximumSize(512)
            .expireAfterWrite(Duration.ofSeconds(30))
            .build();
    private final Clock clock = Clock.systemUTC();

    public CommunityService(
            CommunityMapper mapper,
            NotificationWriter notifications,
            StringRedisTemplate redis,
            ObjectMapper objectMapper
    ) {
        this.mapper = mapper;
        this.notifications = notifications;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public CommunityViews.Page<CommunityViews.PostSummary> posts(
            AuthenticatedPrincipal principal,
            int page,
            int size,
            Integer categoryId,
            String keyword,
            String tag,
            String sort
    ) {
        PageBounds bounds = page(page, size);
        Integer category = categoryId == null ? null : validCategory(categoryId);
        String normalizedKeyword = optional(keyword, 100);
        String normalizedTag = optional(tag, 30);
        String normalizedSort = sort(sort);
        Long viewerId = userId(principal);
        Supplier<CommunityViews.Page<CommunityViews.PostSummary>> loader =
                () -> loadPosts(
                        viewerId,
                        bounds,
                        category,
                        normalizedKeyword,
                        normalizedTag,
                        normalizedSort
                );
        if (viewerId == null
                && (normalizedSort.equals("HOT")
                || normalizedSort.equals("FEATURED"))) {
            String key = "cc:community:public:"
                    + publicVersion()
                    + ":posts:"
                    + Objects.hash(
                            bounds.page(),
                            bounds.size(),
                            category,
                            normalizedKeyword,
                            normalizedTag,
                            normalizedSort
                    );
            return cached(
                    key,
                    Duration.ofMinutes(5),
                    new TypeReference<>() {
                    },
                    loader
            );
        }
        return loader.get();
    }

    private CommunityViews.Page<CommunityViews.PostSummary> loadPosts(
            Long viewerId,
            PageBounds bounds,
            Integer category,
            String keyword,
            String tag,
            String sort
    ) {
        return new CommunityViews.Page<>(
                mapper.findPosts(
                        viewerId,
                        category,
                        keyword,
                        tag,
                        sort,
                        bounds.size(),
                        bounds.offset()
                ),
                bounds.page(),
                bounds.size(),
                mapper.countPosts(
                        category,
                        keyword,
                        tag,
                        sort
                )
        );
    }

    @Transactional
    public CommunityViews.PostDetail detail(
            long postId,
            AuthenticatedPrincipal principal
    ) {
        if (postId <= 0) {
            throw CommunityException.validation();
        }
        Long viewerId = userId(principal);
        CommunityViews.PostDetail detail = mapper.findPost(postId, viewerId);
        if (detail == null) {
            throw CommunityException.notFound();
        }
        mapper.increaseViewCount(postId);
        if (viewerId != null) {
            mapper.recordView(viewerId, postId);
            invalidateUser(viewerId);
        }
        return new CommunityViews.PostDetail(
                detail.id(),
                detail.authorId(),
                detail.authorName(),
                detail.authorAvatarUrl(),
                detail.categoryId(),
                detail.title(),
                detail.summary(),
                detail.tags(),
                detail.content(),
                detail.viewCount() + 1,
                detail.likeCount(),
                detail.commentCount(),
                detail.favoriteCount(),
                detail.hot(),
                detail.featured(),
                detail.liked(),
                detail.favorited(),
                detail.followingAuthor(),
                detail.publishedAt(),
                detail.updatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<CommunityViews.CategoryCount> categoryCounts() {
        return mapper.categoryCounts();
    }

    @Transactional(readOnly = true)
    public List<CommunityViews.TagCount> hotTags() {
        return cached(
                "cc:community:public:" + publicVersion() + ":hot-tags",
                Duration.ofMinutes(10),
                new TypeReference<>() {
                },
                this::loadHotTags
        );
    }

    private List<CommunityViews.TagCount> loadHotTags() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String raw : mapper.recentTagValues()) {
            if (raw == null) {
                continue;
            }
            for (String value : raw.split(",")) {
                String tag = value.trim();
                if (!tag.isEmpty()) {
                    counts.merge(tag, 1L, Long::sum);
                }
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(
                        Comparator.reverseOrder()
                ).thenComparing(Map.Entry.comparingByKey()))
                .limit(12)
                .map(entry -> new CommunityViews.TagCount(
                        entry.getKey(),
                        entry.getValue()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public CommunityViews.Stats stats() {
        return cached(
                "cc:community:public:" + publicVersion() + ":stats",
                Duration.ofMinutes(5),
                new TypeReference<>() {
                },
                mapper::stats
        );
    }

    @Transactional(readOnly = true)
    public CommunityViews.Page<CommunityViews.Comment> comments(
            long postId,
            int page,
            int size
    ) {
        if (postId <= 0 || mapper.findPublishedOwner(postId) == null) {
            throw CommunityException.notFound();
        }
        PageBounds bounds = page(page, size);
        return new CommunityViews.Page<>(
                mapper.findComments(postId, bounds.size(), bounds.offset()),
                bounds.page(),
                bounds.size(),
                mapper.countComments(postId)
        );
    }

    @Transactional
    public long createPost(long userId, CommunityRequests.WritePost request) {
        PostWrite row = write(null, userId, request);
        if (mapper.insertPost(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("Community post was not inserted");
        }
        invalidatePublic();
        invalidateUser(userId);
        return row.getId();
    }

    @Transactional(readOnly = true)
    public CommunityViews.EditablePost ownedPost(long userId, long postId) {
        CommunityViews.EditablePost post = mapper.findOwnedPost(postId, userId);
        if (post == null) {
            throw CommunityException.notFound();
        }
        return post;
    }

    @Transactional
    public void updatePost(
            long userId,
            long postId,
            CommunityRequests.WritePost request
    ) {
        if (postId <= 0) {
            throw CommunityException.validation();
        }
        PostWrite row = write(postId, userId, request);
        if (mapper.updatePost(row) != 1) {
            throw CommunityException.forbidden();
        }
        invalidatePublic();
        invalidateUser(userId);
    }

    @Transactional
    public void deletePost(long userId, long postId) {
        if (postId <= 0) {
            throw CommunityException.validation();
        }
        if (mapper.deleteOwnedPost(postId, userId) != 1) {
            throw CommunityException.forbidden();
        }
        invalidatePublic();
        invalidateUser(userId);
    }

    @Transactional
    public long comment(
            long userId,
            long postId,
            CommunityRequests.WriteComment request
    ) {
        PostOwner post = requirePublished(postId);
        Long parentId = request.parentId();
        if (parentId != null
                && (parentId <= 0 || mapper.countValidParent(parentId, postId) != 1)) {
            throw CommunityException.validation();
        }
        CommentWrite row = new CommentWrite(
                postId,
                userId,
                parentId,
                required(request.content(), 1000)
        );
        if (mapper.insertComment(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("Community comment was not inserted");
        }
        mapper.increaseCommentCount(postId);
        if (post.authorId() != userId) {
            notifications.community(
                    NotificationType.COMMUNITY_POST_COMMENTED,
                    row.getId(),
                    0,
                    post.authorId(),
                    userName(userId),
                    post.title(),
                    postId,
                    now()
            );
        }
        invalidatePublic();
        invalidateUser(userId);
        invalidateUser(post.authorId());
        return row.getId();
    }

    @Transactional
    public CommunityViews.InteractionState setLiked(
            long userId,
            long postId,
            boolean active
    ) {
        PostOwner post = requirePublished(postId);
        int changed;
        InteractionWrite row = new InteractionWrite(postId, userId);
        if (active) {
            changed = mapper.countActiveLike(postId, userId) == 0
                    ? mapper.activateLike(row)
                    : 0;
            if (changed > 0) {
                mapper.changeLikeCount(postId, 1);
                if (post.authorId() != userId) {
                    notifications.community(
                            NotificationType.COMMUNITY_POST_LIKED,
                            row.getId(),
                            now().toEpochMilli(),
                            post.authorId(),
                            userName(userId),
                            post.title(),
                            postId,
                            now()
                    );
                }
            }
        } else {
            changed = mapper.deactivateLike(postId, userId);
            if (changed > 0) {
                mapper.changeLikeCount(postId, -1);
            }
        }
        CommunityViews.PostDetail detail = mapper.findPost(postId, userId);
        invalidatePublic();
        invalidateUser(userId);
        invalidateUser(post.authorId());
        return new CommunityViews.InteractionState(active, detail.likeCount());
    }

    @Transactional
    public CommunityViews.InteractionState setFavorited(
            long userId,
            long postId,
            boolean active
    ) {
        PostOwner post = requirePublished(postId);
        int changed;
        if (active) {
            changed = mapper.countActiveFavorite(postId, userId) == 0
                    ? mapper.activateFavorite(new InteractionWrite(postId, userId))
                    : 0;
            if (changed > 0) {
                mapper.changeFavoriteCount(postId, 1);
            }
        } else {
            changed = mapper.deactivateFavorite(postId, userId);
            if (changed > 0) {
                mapper.changeFavoriteCount(postId, -1);
            }
        }
        CommunityViews.PostDetail detail = mapper.findPost(postId, userId);
        invalidatePublic();
        invalidateUser(userId);
        invalidateUser(post.authorId());
        return new CommunityViews.InteractionState(active, detail.favoriteCount());
    }

    @Transactional
    public CommunityViews.InteractionState setFollowing(
            long userId,
            long targetId,
            boolean active
    ) {
        if (targetId <= 0 || targetId == userId
                || mapper.countActiveUser(targetId) != 1) {
            throw CommunityException.validation();
        }
        int changed;
        FollowWrite row = new FollowWrite(userId, targetId);
        if (active) {
            changed = mapper.countActiveFollow(userId, targetId) == 0
                    ? mapper.activateFollow(row)
                    : 0;
            if (changed > 0) {
                notifications.community(
                        NotificationType.COMMUNITY_USER_FOLLOWED,
                        row.getId(),
                        now().toEpochMilli(),
                        targetId,
                        userName(userId),
                        "",
                        null,
                        now()
                );
            }
        } else {
            changed = mapper.deactivateFollow(userId, targetId);
        }
        invalidateUser(userId);
        invalidateUser(targetId);
        long count = mapper.countFollowers(targetId);
        return new CommunityViews.InteractionState(active, count);
    }

    @Transactional(readOnly = true)
    public CommunityViews.CenterStats centerStats(long userId) {
        return cached(
                "cc:community:user:" + userId + ":" + userVersion(userId) + ":stats",
                Duration.ofMinutes(3),
                new TypeReference<>() {
                },
                () -> mapper.centerStats(userId)
        );
    }

    @Transactional(readOnly = true)
    public CommunityViews.Page<CommunityViews.EditablePost> ownedPosts(
            long userId,
            String status,
            int page,
            int size
    ) {
        PageBounds bounds = page(page, size);
        String normalized = postStatusOptional(status);
        return new CommunityViews.Page<>(
                mapper.findOwnedPosts(
                        userId,
                        normalized,
                        bounds.size(),
                        bounds.offset()
                ),
                bounds.page(),
                bounds.size(),
                mapper.countOwnedPosts(userId, normalized)
        );
    }

    @Transactional(readOnly = true)
    public CommunityViews.Page<CommunityViews.PostSummary> favorites(
            long userId,
            int page,
            int size
    ) {
        PageBounds bounds = page(page, size);
        return new CommunityViews.Page<>(
                mapper.findFavorites(userId, bounds.size(), bounds.offset()),
                bounds.page(),
                bounds.size(),
                mapper.countFavorites(userId)
        );
    }

    @Transactional(readOnly = true)
    public CommunityViews.Page<CommunityViews.PostSummary> history(
            long userId,
            int page,
            int size
    ) {
        PageBounds bounds = page(page, size);
        return new CommunityViews.Page<>(
                mapper.findHistory(userId, bounds.size(), bounds.offset()),
                bounds.page(),
                bounds.size(),
                mapper.countHistory(userId)
        );
    }

    @Transactional
    public void clearHistory(long userId) {
        mapper.clearHistory(userId);
    }

    @Transactional(readOnly = true)
    public CommunityViews.Page<CommunityViews.UserBrief> following(
            long userId,
            int page,
            int size
    ) {
        PageBounds bounds = page(page, size);
        return cached(
                "cc:community:user:" + userId + ":" + userVersion(userId)
                        + ":following:" + bounds.page() + ":" + bounds.size(),
                Duration.ofMinutes(3),
                new TypeReference<>() {
                },
                () -> new CommunityViews.Page<>(
                        mapper.findFollowing(userId, bounds.size(), bounds.offset()),
                        bounds.page(),
                        bounds.size(),
                        mapper.countFollowing(userId)
                )
        );
    }

    @Transactional(readOnly = true)
    public CommunityViews.Page<CommunityViews.UserBrief> followers(
            long userId,
            int page,
            int size
    ) {
        PageBounds bounds = page(page, size);
        return cached(
                "cc:community:user:" + userId + ":" + userVersion(userId)
                        + ":followers:" + bounds.page() + ":" + bounds.size(),
                Duration.ofMinutes(3),
                new TypeReference<>() {
                },
                () -> new CommunityViews.Page<>(
                        mapper.findFollowers(userId, bounds.size(), bounds.offset()),
                        bounds.page(),
                        bounds.size(),
                        mapper.countFollowers(userId)
                )
        );
    }

    @Transactional
    public void refreshRanks() {
        mapper.reconcileInteractionCounts();
        mapper.refreshHotRanks();
        mapper.refreshFeaturedRanks();
        invalidatePublic();
    }

    private PostOwner requirePublished(long postId) {
        if (postId <= 0) {
            throw CommunityException.validation();
        }
        PostOwner owner = mapper.findPublishedOwner(postId);
        if (owner == null) {
            throw CommunityException.notFound();
        }
        return owner;
    }

    private String userName(long userId) {
        String value = mapper.findUserName(userId);
        if (value == null) {
            throw CommunityException.validation();
        }
        return value;
    }

    private PostWrite write(
            Long postId,
            long userId,
            CommunityRequests.WritePost request
    ) {
        return new PostWrite(
                postId,
                userId,
                validCategory(request.categoryId()),
                required(request.title(), 120),
                optional(request.summary(), 300),
                normalizeTags(request.tags()),
                required(request.content(), 50000),
                postStatus(request.status())
        );
    }

    private int validCategory(Integer value) {
        if (value == null || value < 1 || value > 20) {
            throw CommunityException.validation();
        }
        return value;
    }

    private String postStatus(String value) {
        String normalized = required(value, 16).toUpperCase(Locale.ROOT);
        if (!normalized.equals("DRAFT") && !normalized.equals("PUBLISHED")) {
            throw CommunityException.validation();
        }
        return normalized;
    }

    private String postStatusOptional(String value) {
        return value == null || value.isBlank() ? null : postStatus(value);
    }

    private String sort(String value) {
        String normalized = value == null || value.isBlank()
                ? "RELEVANCE"
                : value.trim().toUpperCase(Locale.ROOT);
        if (!List.of("RELEVANCE", "NEWEST", "HOT", "FEATURED")
                .contains(normalized)) {
            throw CommunityException.validation();
        }
        return normalized;
    }

    private String normalizeTags(String value) {
        String optional = optional(value, 255);
        if (optional == null) {
            return null;
        }
        List<String> normalized = new ArrayList<>();
        for (String item : optional.split(",")) {
            String tag = item.trim();
            if (!tag.isEmpty() && tag.length() <= 30 && !normalized.contains(tag)) {
                normalized.add(tag);
            }
        }
        if (normalized.size() > 8) {
            throw CommunityException.validation();
        }
        String result = String.join(",", normalized);
        return result.isBlank() ? null : result;
    }

    private String required(String value, int maxLength) {
        if (value == null) {
            throw CommunityException.validation();
        }
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > maxLength) {
            throw CommunityException.validation();
        }
        return normalized;
    }

    private String optional(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw CommunityException.validation();
        }
        return normalized;
    }

    private Long userId(AuthenticatedPrincipal principal) {
        return principal != null && principal.principalType() == PrincipalType.USER
                ? principal.principalId()
                : null;
    }

    private PageBounds page(int page, int size) {
        if (page < 1 || size < 1 || size > 50) {
            throw CommunityException.validation();
        }
        return new PageBounds(page, size, Math.multiplyExact(page - 1, size));
    }

    private Instant now() {
        return clock.instant();
    }

    private String publicVersion() {
        return version("cc:community:public-version");
    }

    private String userVersion(long userId) {
        return version("cc:community:user-version:" + userId);
    }

    private String version(String key) {
        try {
            String value = redis.opsForValue().get(key);
            return value == null ? "0" : value;
        } catch (RuntimeException ignored) {
            return "0";
        }
    }

    private void invalidatePublic() {
        invalidateLocal("cc:community:public:");
        increment("cc:community:public-version");
    }

    private void invalidateUser(long userId) {
        invalidateLocal("cc:community:user:" + userId + ":");
        increment("cc:community:user-version:" + userId);
    }

    private void invalidateLocal(String prefix) {
        localCache.asMap().keySet().removeIf(key -> key.startsWith(prefix));
    }

    private void increment(String key) {
        try {
            redis.opsForValue().increment(key);
        } catch (RuntimeException ignored) {
            // Redis is an optimization; MySQL remains authoritative.
        }
    }

    private <T> T cached(
            String key,
            Duration ttl,
            TypeReference<T> type,
            Supplier<T> loader
    ) {
        String localValue = localCache.getIfPresent(key);
        if (localValue != null) {
            try {
                return objectMapper.readValue(localValue, type);
            } catch (Exception ignored) {
                localCache.invalidate(key);
            }
        }
        try {
            String value = redis.opsForValue().get(key);
            if (value != null) {
                localCache.put(key, value);
                return objectMapper.readValue(value, type);
            }
        } catch (Exception ignored) {
            // Fall through to MySQL.
        }
        T value = loader.get();
        try {
            String serialized = objectMapper.writeValueAsString(value);
            localCache.put(key, serialized);
            redis.opsForValue().set(
                    key,
                    serialized,
                    ttl
            );
        } catch (Exception ignored) {
            // Redis is an optimization; returning MySQL data is sufficient.
        }
        return value;
    }

    private record PageBounds(int page, int size, int offset) {
    }
}
