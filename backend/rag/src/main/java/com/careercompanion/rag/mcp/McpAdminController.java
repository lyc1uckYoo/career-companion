package com.careercompanion.rag.mcp;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Profile;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@Profile("identity")
@Validated
@RequestMapping("/api/admin/mcp")
@RequirePermission(Permission.ADMIN_AI_MANAGE)
public class McpAdminController {

    private final McpHttpClient client;

    public McpAdminController(McpHttpClient client) {
        this.client = client;
    }

    @GetMapping("/catalog")
    public ApplicationApiResponse<McpCatalogSnapshot> catalog() {
        return ApplicationApiResponse.success(
                client.catalog(),
                traceId()
        );
    }

    @PostMapping("/refresh")
    public ApplicationApiResponse<McpCatalogSnapshot> refresh() {
        return ApplicationApiResponse.success(
                client.refresh(),
                traceId()
        );
    }

    @PostMapping("/resources/read")
    public ApplicationApiResponse<JsonNode> read(
            @Valid @RequestBody ResourceRequest request
    ) {
        return ApplicationApiResponse.success(
                client.readResource(request.uri()),
                traceId()
        );
    }

    @PostMapping("/prompts/get")
    public ApplicationApiResponse<JsonNode> prompt(
            @Valid @RequestBody PromptRequest request
    ) {
        return ApplicationApiResponse.success(
                client.getPrompt(request.name(), request.arguments()),
                traceId()
        );
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }

    public record ResourceRequest(
            @NotBlank @Size(max = 1000) String uri
    ) {
    }

    public record PromptRequest(
            @NotBlank @Size(max = 200) String name,
            Map<
                    @NotBlank @Size(max = 100) String,
                    @Size(max = 500) String
                    > arguments
    ) {
        public PromptRequest {
            arguments = arguments == null ? Map.of() : Map.copyOf(arguments);
        }
    }
}
