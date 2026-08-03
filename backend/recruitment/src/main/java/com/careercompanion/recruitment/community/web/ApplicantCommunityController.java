package com.careercompanion.recruitment.community.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.community.application.CommunityService;
import com.careercompanion.recruitment.community.application.CommunityViews;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequestMapping("/api/applicant/community")
@RequirePermission(Permission.COMMUNITY_USE)
public class ApplicantCommunityController {

    private final CommunityService service;

    public ApplicantCommunityController(CommunityService service) {
        this.service = service;
    }

    @PostMapping("/posts")
    public ApplicationApiResponse<Long> create(
            @Valid @RequestBody CommunityRequests.WritePost request
    ) {
        return ok(service.createPost(userId(), request));
    }

    @GetMapping("/posts/{postId}")
    public ApplicationApiResponse<CommunityViews.EditablePost> edit(
            @PathVariable long postId
    ) {
        return ok(service.ownedPost(userId(), postId));
    }

    @PutMapping("/posts/{postId}")
    public ApplicationApiResponse<Void> update(
            @PathVariable long postId,
            @Valid @RequestBody CommunityRequests.WritePost request
    ) {
        service.updatePost(userId(), postId, request);
        return ok(null);
    }

    @DeleteMapping("/posts/{postId}")
    public ApplicationApiResponse<Void> delete(@PathVariable long postId) {
        service.deletePost(userId(), postId);
        return ok(null);
    }

    @PostMapping("/posts/{postId}/comments")
    public ApplicationApiResponse<Long> comment(
            @PathVariable long postId,
            @Valid @RequestBody CommunityRequests.WriteComment request
    ) {
        return ok(service.comment(userId(), postId, request));
    }

    @PutMapping("/posts/{postId}/like")
    public ApplicationApiResponse<CommunityViews.InteractionState> like(
            @PathVariable long postId
    ) {
        return ok(service.setLiked(userId(), postId, true));
    }

    @DeleteMapping("/posts/{postId}/like")
    public ApplicationApiResponse<CommunityViews.InteractionState> unlike(
            @PathVariable long postId
    ) {
        return ok(service.setLiked(userId(), postId, false));
    }

    @PutMapping("/posts/{postId}/favorite")
    public ApplicationApiResponse<CommunityViews.InteractionState> favorite(
            @PathVariable long postId
    ) {
        return ok(service.setFavorited(userId(), postId, true));
    }

    @DeleteMapping("/posts/{postId}/favorite")
    public ApplicationApiResponse<CommunityViews.InteractionState> unfavorite(
            @PathVariable long postId
    ) {
        return ok(service.setFavorited(userId(), postId, false));
    }

    @PutMapping("/follows/{targetId}")
    public ApplicationApiResponse<CommunityViews.InteractionState> follow(
            @PathVariable long targetId
    ) {
        return ok(service.setFollowing(userId(), targetId, true));
    }

    @DeleteMapping("/follows/{targetId}")
    public ApplicationApiResponse<CommunityViews.InteractionState> unfollow(
            @PathVariable long targetId
    ) {
        return ok(service.setFollowing(userId(), targetId, false));
    }

    @GetMapping("/center/stats")
    public ApplicationApiResponse<CommunityViews.CenterStats> stats() {
        return ok(service.centerStats(userId()));
    }

    @GetMapping("/center/posts")
    public ApplicationApiResponse<CommunityViews.Page<CommunityViews.EditablePost>> posts(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ok(service.ownedPosts(userId(), status, page, size));
    }

    @GetMapping("/center/favorites")
    public ApplicationApiResponse<CommunityViews.Page<CommunityViews.PostSummary>> favorites(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ok(service.favorites(userId(), page, size));
    }

    @GetMapping("/center/history")
    public ApplicationApiResponse<CommunityViews.Page<CommunityViews.PostSummary>> history(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ok(service.history(userId(), page, size));
    }

    @DeleteMapping("/center/history")
    public ApplicationApiResponse<Void> clearHistory() {
        service.clearHistory(userId());
        return ok(null);
    }

    @GetMapping("/center/following")
    public ApplicationApiResponse<CommunityViews.Page<CommunityViews.UserBrief>> following(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ok(service.following(userId(), page, size));
    }

    @GetMapping("/center/followers")
    public ApplicationApiResponse<CommunityViews.Page<CommunityViews.UserBrief>> followers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ok(service.followers(userId(), page, size));
    }

    private long userId() {
        return PrincipalContext.require().principalId();
    }

    private <T> ApplicationApiResponse<T> ok(T data) {
        return ApplicationApiResponse.success(data, UUID.randomUUID().toString());
    }
}
