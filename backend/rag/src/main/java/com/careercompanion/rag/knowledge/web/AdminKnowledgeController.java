package com.careercompanion.rag.knowledge.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.rag.knowledge.application.KnowledgeIngestionService;
import com.careercompanion.rag.knowledge.application.KnowledgeBaseVisibility;
import com.careercompanion.rag.knowledge.application.KnowledgeViews;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@Profile("identity")
@Validated
@RequestMapping("/api/admin/knowledge-bases")
@RequirePermission(Permission.ADMIN_AI_MANAGE)
public class AdminKnowledgeController {

    private final KnowledgeIngestionService service;

    public AdminKnowledgeController(KnowledgeIngestionService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApplicationApiResponse<KnowledgeViews.Base>> create(
            @Valid @RequestBody CreateBaseRequest request
    ) {
        String traceId = traceId();
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApplicationApiResponse.success(
                        service.createBase(
                                PrincipalContext.require().principalId(),
                                request.name(),
                                request.description(),
                                request.visibility()
                        ),
                        traceId
                )
        );
    }

    @GetMapping
    public ApplicationApiResponse<List<KnowledgeViews.Base>> list() {
        return ApplicationApiResponse.success(service.bases(), traceId());
    }

    @GetMapping("/{baseId}")
    public ApplicationApiResponse<KnowledgeViews.BaseDetail> detail(
            @PathVariable long baseId
    ) {
        return ApplicationApiResponse.success(
                service.baseDetail(baseId),
                traceId()
        );
    }

    @GetMapping("/{baseId}/acl")
    public ApplicationApiResponse<List<KnowledgeViews.AclEntry>> acl(
            @PathVariable long baseId
    ) {
        return ApplicationApiResponse.success(service.acl(baseId), traceId());
    }

    @PutMapping("/{baseId}/acl")
    public ApplicationApiResponse<List<KnowledgeViews.AclEntry>> replaceAcl(
            @PathVariable long baseId,
            @Valid @RequestBody ReplaceAclRequest request
    ) {
        return ApplicationApiResponse.success(
                service.replaceAcl(
                        PrincipalContext.require().principalId(),
                        baseId,
                        request.entries()
                ),
                traceId()
        );
    }

    @PostMapping(
            path = "/{baseId}/documents",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApplicationApiResponse<KnowledgeViews.Task>> upload(
            @PathVariable long baseId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String sourceUrl
    ) {
        String traceId = traceId();
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApplicationApiResponse.success(
                        service.addDocument(
                                PrincipalContext.require().principalId(),
                                baseId,
                                sourceUrl,
                                file
                        ),
                        traceId
                )
        );
    }

    @PutMapping(
            path = "/{baseId}/documents/{documentId}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ApplicationApiResponse<KnowledgeViews.Task> update(
            @PathVariable long baseId,
            @PathVariable long documentId,
            @RequestParam("file") MultipartFile file
    ) {
        return ApplicationApiResponse.success(
                service.updateDocument(baseId, documentId, file),
                traceId()
        );
    }

    @PostMapping("/{baseId}/documents/{documentId}/reindex")
    public ApplicationApiResponse<KnowledgeViews.Task> reindex(
            @PathVariable long baseId,
            @PathVariable long documentId
    ) {
        return ApplicationApiResponse.success(
                service.reindex(baseId, documentId),
                traceId()
        );
    }

    @DeleteMapping("/{baseId}/documents/{documentId}")
    public ResponseEntity<Void> delete(
            @PathVariable long baseId,
            @PathVariable long documentId
    ) {
        service.deleteDocument(baseId, documentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tasks/{taskId}")
    public ApplicationApiResponse<KnowledgeViews.Task> task(
            @PathVariable String taskId
    ) {
        return ApplicationApiResponse.success(service.task(taskId), traceId());
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }

    public record CreateBaseRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 500) String description,
            KnowledgeBaseVisibility visibility
    ) {
    }

    public record ReplaceAclRequest(
            @Size(max = 200) List<KnowledgeViews.AclEntry> entries
    ) {
    }
}
