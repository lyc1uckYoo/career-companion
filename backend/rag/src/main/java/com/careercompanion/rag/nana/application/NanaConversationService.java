package com.careercompanion.rag.nana.application;

import com.careercompanion.ai.AiChatMessage;
import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.rag.nana.persistence.NanaConversationMapper;
import com.careercompanion.rag.nana.tool.NanaToolResult;
import com.careercompanion.rag.nana.tool.NanaToolSuggestion;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@Profile("identity")
public class NanaConversationService {

    private static final int MAX_CONVERSATIONS = 50;
    private static final int MAX_HISTORY_MESSAGES = 200;
    private static final int CONTEXT_MESSAGE_LIMIT = 16;
    private static final int CONTEXT_CHARACTER_LIMIT = 12_000;
    private static final int MAX_TITLE_CODE_POINTS = 30;
    private static final Pattern TITLE_PREFIX = Pattern.compile(
            "^(?:#{1,6}\\s*)?(?:(?:会话)?标题\\s*[:：]\\s*)?"
    );

    private final NanaConversationMapper mapper;
    private final ObjectMapper objectMapper;

    public NanaConversationService(
            NanaConversationMapper mapper,
            ObjectMapper objectMapper
    ) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Turn beginTurn(
            AuthenticatedPrincipal principal,
            String requestedConversationId,
            String prompt,
            String traceId
    ) {
        boolean newConversation = requestedConversationId == null
                || requestedConversationId.isBlank();
        String conversationId = newConversation
                ? UUID.randomUUID().toString()
                : requestedConversationId.trim();
        Instant now = Instant.now();
        if (newConversation) {
            mapper.insertConversation(
                    conversationId,
                    principal.principalType(),
                    principal.principalId(),
                    titleFrom(prompt),
                    now
            );
        } else {
            requireOwned(principal, conversationId);
        }

        String userMessageId = UUID.randomUUID().toString();
        String assistantMessageId = UUID.randomUUID().toString();
        mapper.insertMessage(
                userMessageId,
                conversationId,
                "user",
                prompt,
                "",
                "COMPLETE",
                traceId,
                now
        );
        mapper.insertMessage(
                assistantMessageId,
                conversationId,
                "assistant",
                "",
                "",
                "STREAMING",
                traceId,
                now
        );
        mapper.touchConversation(conversationId, now);
        return new Turn(
                conversationId,
                userMessageId,
                assistantMessageId,
                newConversation
        );
    }

    @Transactional
    public void updateGeneratedTitle(
            AuthenticatedPrincipal principal,
            String conversationId,
            String generatedTitle
    ) {
        String title = normalizeGeneratedTitle(generatedTitle);
        if (title.isBlank()) {
            return;
        }
        mapper.updateConversationTitle(
                conversationId,
                principal.principalType(),
                principal.principalId(),
                title,
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public List<AiChatMessage> context(
            AuthenticatedPrincipal principal,
            String conversationId
    ) {
        requireOwned(principal, conversationId);
        List<NanaConversationMapper.ContextMessage> recent =
                mapper.findRecentContext(
                        conversationId,
                        CONTEXT_MESSAGE_LIMIT
                );
        int characters = 0;
        int start = recent.size();
        while (start > 0) {
            String content = recent.get(start - 1).content();
            int next = characters + content.length();
            if (characters > 0 && next > CONTEXT_CHARACTER_LIMIT) {
                break;
            }
            characters = next;
            start--;
        }
        List<AiChatMessage> result = new ArrayList<>();
        for (int index = start; index < recent.size(); index++) {
            NanaConversationMapper.ContextMessage message =
                    recent.get(index);
            result.add(new AiChatMessage(
                    message.role(),
                    message.content()
            ));
        }
        return List.copyOf(result);
    }

    @Transactional
    public void completeAssistant(
            String conversationId,
            String messageId,
            String content,
            String reasoning,
            String status,
            List<NanaToolResult> toolResults,
            List<NanaToolSuggestion> suggestions
    ) {
        completeAssistant(
                conversationId,
                messageId,
                content,
                reasoning,
                status,
                toolResults,
                suggestions,
                null
        );
    }

    @Transactional
    public void completeAssistant(
            String conversationId,
            String messageId,
            String content,
            String reasoning,
            String status,
            List<NanaToolResult> toolResults,
            List<NanaToolSuggestion> suggestions,
            NanaWorkflowService.WorkflowSnapshot workflow
    ) {
        Instant now = Instant.now();
        mapper.completeAssistant(
                messageId,
                conversationId,
                content == null ? "" : content,
                reasoning == null ? "" : reasoning,
                extensionsJson(toolResults, suggestions, workflow),
                status,
                now
        );
        mapper.touchConversation(conversationId, now);
    }

    @Transactional(readOnly = true)
    public NanaConversationViews.ConversationList conversations(
            AuthenticatedPrincipal principal,
            int limit
    ) {
        requireLimit(limit, MAX_CONVERSATIONS);
        return new NanaConversationViews.ConversationList(
                mapper.findConversations(
                        principal.principalType(),
                        principal.principalId(),
                        limit
                )
        );
    }

    @Transactional(readOnly = true)
    public NanaConversationViews.MessageList messages(
            AuthenticatedPrincipal principal,
            String conversationId,
            int limit
    ) {
        requireLimit(limit, MAX_HISTORY_MESSAGES);
        NanaConversationViews.Conversation conversation =
                mapper.findConversation(
                        conversationId,
                        principal.principalType(),
                        principal.principalId()
                );
        if (conversation == null) {
            throw notFound();
        }
        return new NanaConversationViews.MessageList(
                conversationId,
                conversation.title(),
                mapper.findMessages(conversationId, limit).stream()
                        .map(this::messageView)
                        .toList()
        );
    }

    @Transactional
    public void delete(
            AuthenticatedPrincipal principal,
            String conversationId
    ) {
        int affected = mapper.deleteConversation(
                conversationId,
                principal.principalType(),
                principal.principalId()
        );
        if (affected == 0) {
            throw notFound();
        }
    }

    private void requireOwned(
            AuthenticatedPrincipal principal,
            String conversationId
    ) {
        if (mapper.countOwnedConversation(
                conversationId,
                principal.principalType(),
                principal.principalId()
        ) == 0) {
            throw notFound();
        }
    }

    private void requireLimit(int limit, int max) {
        if (limit < 1 || limit > max) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "NANA_VALIDATION_FAILED",
                    "NaNa 请求参数不符合要求"
            );
        }
    }

    private String titleFrom(String prompt) {
        int[] codePoints = prompt.trim().codePoints().toArray();
        int length = Math.min(codePoints.length, MAX_TITLE_CODE_POINTS);
        String title = new String(codePoints, 0, length);
        return codePoints.length > length ? title + "…" : title;
    }

    private NanaConversationViews.Message messageView(
            NanaConversationMapper.StoredMessage message
    ) {
        Extensions extensions = extensions(message.extensionsJson());
        return new NanaConversationViews.Message(
                message.messageId(),
                message.role(),
                message.content(),
                message.reasoning(),
                message.status(),
                message.traceId(),
                extensions.toolResults(),
                extensions.suggestions(),
                extensions.workflow(),
                message.createdAt(),
                message.updatedAt()
        );
    }

    private String extensionsJson(
            List<NanaToolResult> toolResults,
            List<NanaToolSuggestion> suggestions,
            NanaWorkflowService.WorkflowSnapshot workflow
    ) {
        if ((toolResults == null || toolResults.isEmpty())
                && (suggestions == null || suggestions.isEmpty())
                && workflow == null) {
            return null;
        }
        try {
            java.util.Map<String, Object> extensions =
                    new java.util.LinkedHashMap<>();
            if (toolResults != null && !toolResults.isEmpty()) {
                extensions.put("toolResults", toolResults);
            }
            if (suggestions != null && !suggestions.isEmpty()) {
                extensions.put("suggestions", suggestions);
            }
            if (workflow != null) {
                extensions.put("workflow", workflow);
            }
            return objectMapper.writeValueAsString(
                    extensions
            );
        }
        catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Unable to persist NaNa tool results",
                    exception
            );
        }
    }

    private Extensions extensions(String extensionsJson) {
        if (extensionsJson == null || extensionsJson.isBlank()) {
            return Extensions.empty();
        }
        try {
            JsonNode root = objectMapper.readTree(extensionsJson);
            JsonNode results = root.get("toolResults");
            JsonNode suggestions = root.get("suggestions");
            JsonNode workflow = root.get("workflow");
            return new Extensions(
                    results == null || !results.isArray()
                            ? List.of()
                            : objectMapper.convertValue(
                                    results,
                                    new TypeReference<List<NanaToolResult>>() {
                                    }
                            ),
                    suggestions == null || !suggestions.isArray()
                            ? List.of()
                            : objectMapper.convertValue(
                                    suggestions,
                                    new TypeReference<
                                            List<NanaToolSuggestion>>() {
                                    }
                            ),
                    workflow == null || !workflow.isObject()
                            ? null
                            : objectMapper.convertValue(
                                    workflow,
                                    NanaWorkflowService
                                            .WorkflowSnapshot.class
                            )
            );
        }
        catch (RuntimeException | JsonProcessingException exception) {
            return Extensions.empty();
        }
    }

    private record Extensions(
            List<NanaToolResult> toolResults,
            List<NanaToolSuggestion> suggestions,
            NanaWorkflowService.WorkflowSnapshot workflow
    ) {
        private static Extensions empty() {
            return new Extensions(List.of(), List.of(), null);
        }
    }

    private String normalizeGeneratedTitle(String generatedTitle) {
        if (generatedTitle == null) {
            return "";
        }
        String title = generatedTitle
                .strip()
                .replaceFirst(
                        "(?is)^```[\\p{Alnum}_+-]*\\s*",
                        ""
                )
                .replaceFirst("(?s)\\s*```\\s*$", "")
                .lines()
                .map(String::strip)
                .filter(line -> !line.isBlank())
                .findFirst()
                .orElse("");
        title = TITLE_PREFIX.matcher(title).replaceFirst("").strip();
        title = title
                .replaceFirst("^[\"'“‘]+", "")
                .replaceFirst("[\"'”’。.!！?？:：;；]+$", "")
                .strip();
        int[] codePoints = title.codePoints().toArray();
        int length = Math.min(
                codePoints.length,
                MAX_TITLE_CODE_POINTS
        );
        return new String(codePoints, 0, length);
    }

    private ApiException notFound() {
        return new ApiException(
                HttpStatus.NOT_FOUND,
                "NANA_CONVERSATION_NOT_FOUND",
                "NaNa 会话不存在或不属于当前账号"
        );
    }

    public record Turn(
            String conversationId,
            String userMessageId,
            String assistantMessageId,
            boolean newConversation
    ) {
    }
}
