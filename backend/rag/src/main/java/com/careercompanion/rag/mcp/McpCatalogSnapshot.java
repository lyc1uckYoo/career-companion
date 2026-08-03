package com.careercompanion.rag.mcp;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;

public record McpCatalogSnapshot(
        String serverId,
        String protocolVersion,
        String serverName,
        String serverVersion,
        String instructions,
        JsonNode capabilities,
        List<Tool> tools,
        List<Resource> resources,
        List<Prompt> prompts,
        Instant discoveredAt
) {
    public McpCatalogSnapshot {
        tools = List.copyOf(tools);
        resources = List.copyOf(resources);
        prompts = List.copyOf(prompts);
    }

    public record Tool(
            String name,
            String title,
            String description,
            JsonNode inputSchema,
            JsonNode annotations
    ) {
    }

    public record Resource(
            String uri,
            String name,
            String title,
            String description,
            String mimeType
    ) {
    }

    public record Prompt(
            String name,
            String title,
            String description,
            JsonNode arguments
    ) {
    }
}
