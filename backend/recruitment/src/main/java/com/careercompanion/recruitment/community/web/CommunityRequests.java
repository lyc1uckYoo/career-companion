package com.careercompanion.recruitment.community.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class CommunityRequests {

    private CommunityRequests() {
    }

    public record WritePost(
            @NotNull @Min(1) @Max(20) Integer categoryId,
            @NotBlank @Size(min = 2, max = 120) String title,
            @Size(max = 300) String summary,
            @Size(max = 255) String tags,
            @NotBlank @Size(max = 50000) String content,
            @NotBlank String status
    ) {
    }

    public record WriteComment(
            Long parentId,
            @NotBlank @Size(max = 1000) String content
    ) {
    }
}
