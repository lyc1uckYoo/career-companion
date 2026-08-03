package com.careercompanion.rag.nana.application;

import com.careercompanion.rag.nana.tool.NanaToolResult;
import com.careercompanion.rag.nana.tool.NanaToolSuggestion;

import java.time.Instant;
import java.util.List;

public final class NanaConversationViews {

    private NanaConversationViews() {
    }

    public record Conversation(
            String conversationId,
            String title,
            String lastMessagePreview,
            Instant createdAt,
            Instant updatedAt,
            Instant lastMessageAt
    ) {
    }

    public record Message(
            String messageId,
            String role,
            String content,
            String reasoning,
            String status,
            String traceId,
            List<NanaToolResult> toolResults,
            List<NanaToolSuggestion> suggestions,
            NanaWorkflowService.WorkflowSnapshot workflow,
            Instant createdAt,
            Instant updatedAt
    ) {
        public Message {
            toolResults = toolResults == null
                    ? List.of()
                    : List.copyOf(toolResults);
            suggestions = suggestions == null
                    ? List.of()
                    : List.copyOf(suggestions);
        }
    }

    public record ConversationList(List<Conversation> items) {
        public ConversationList {
            items = List.copyOf(items);
        }
    }

    public record MessageList(
            String conversationId,
            String title,
            List<Message> items
    ) {
        public MessageList {
            items = List.copyOf(items);
        }
    }
}
