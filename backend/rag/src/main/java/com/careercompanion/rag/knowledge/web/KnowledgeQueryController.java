package com.careercompanion.rag.knowledge.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.rag.knowledge.search.KnowledgeQueryService;
import com.careercompanion.rag.knowledge.search.KnowledgeSearchViews;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Profile;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@Profile("identity")
@Validated
@RequestMapping("/api/knowledge")
@RequirePermission(Permission.IDENTITY_SELF_READ)
public class KnowledgeQueryController {

    private final KnowledgeQueryService service;

    public KnowledgeQueryController(KnowledgeQueryService service) {
        this.service = service;
    }

    @PostMapping("/query")
    public ApplicationApiResponse<KnowledgeSearchViews.Response> query(
            @Valid @RequestBody QueryRequest request
    ) {
        return ApplicationApiResponse.success(
                service.query(
                        PrincipalContext.require(),
                        request.query(),
                        request.conversationId(),
                        request.knowledgeBaseIds(),
                        request.topK()
                ),
                UUID.randomUUID().toString()
        );
    }

    public record QueryRequest(
            @NotBlank @Size(max = 1000) String query,
            @Size(max = 36) String conversationId,
            @Size(max = 50) List<@Min(1) Long> knowledgeBaseIds,
            @Min(1) @Max(12) Integer topK
    ) {
    }
}
