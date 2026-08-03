package com.careercompanion.recruitment.community.web;

import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.PublicEndpoint;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.community.application.CommunityService;
import com.careercompanion.recruitment.community.application.CommunityViews;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@Profile("identity")
@PublicEndpoint
@RequestMapping("/api/community")
public class PublicCommunityController {

    private final CommunityService service;

    public PublicCommunityController(CommunityService service) {
        this.service = service;
    }

    @GetMapping("/posts")
    public ApplicationApiResponse<CommunityViews.Page<CommunityViews.PostSummary>> posts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "RELEVANCE") String sort
    ) {
        return ok(service.posts(
                PrincipalContext.get(),
                page,
                size,
                categoryId,
                keyword,
                tag,
                sort
        ));
    }

    @GetMapping("/posts/{postId}")
    public ApplicationApiResponse<CommunityViews.PostDetail> detail(
            @PathVariable long postId
    ) {
        return ok(service.detail(postId, PrincipalContext.get()));
    }

    @GetMapping("/posts/{postId}/comments")
    public ApplicationApiResponse<CommunityViews.Page<CommunityViews.Comment>> comments(
            @PathVariable long postId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ok(service.comments(postId, page, size));
    }

    @GetMapping("/categories")
    public ApplicationApiResponse<List<CommunityViews.CategoryCount>> categories() {
        return ok(service.categoryCounts());
    }

    @GetMapping("/hot-tags")
    public ApplicationApiResponse<List<CommunityViews.TagCount>> tags() {
        return ok(service.hotTags());
    }

    @GetMapping("/stats")
    public ApplicationApiResponse<CommunityViews.Stats> stats() {
        return ok(service.stats());
    }

    private <T> ApplicationApiResponse<T> ok(T data) {
        return ApplicationApiResponse.success(data, UUID.randomUUID().toString());
    }
}
