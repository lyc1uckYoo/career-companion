package com.careercompanion.recruitment.chat.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.application.web.ApplicationApiResponse;
import com.careercompanion.recruitment.chat.application.ChatService;
import com.careercompanion.recruitment.chat.application.ChatViews;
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

import java.util.List;
import java.util.UUID;

@RestController
@Profile("identity")
@RequestMapping("/api/chat")
@RequirePermission(Permission.CHAT_USE)
public class ChatController {

    private final ChatService service;

    public ChatController(ChatService service) {
        this.service = service;
    }

    @GetMapping("/contacts")
    public ApplicationApiResponse<List<ChatViews.Contact>> contacts() {
        return ApplicationApiResponse.success(service.contacts(principal()), traceId());
    }

    @GetMapping("/threads")
    public ApplicationApiResponse<ChatViews.Page<ChatViews.Thread>> threads(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApplicationApiResponse.success(
                service.threads(principal(), page, size),
                traceId()
        );
    }

    @GetMapping("/conversations/{targetType}/{targetId}/messages")
    public ApplicationApiResponse<ChatViews.Page<ChatViews.Message>> messages(
            @PathVariable PrincipalType targetType,
            @PathVariable long targetId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApplicationApiResponse.success(
                service.messages(principal(), targetType, targetId, page, size),
                traceId()
        );
    }

    @PostMapping("/messages")
    public ApplicationApiResponse<ChatViews.Message> send(
            @Valid @RequestBody ChatRequests.Send request
    ) {
        return ApplicationApiResponse.success(
                service.send(principal(), request),
                traceId()
        );
    }

    @PutMapping("/conversations/{targetType}/{targetId}/read")
    public ApplicationApiResponse<Void> read(
            @PathVariable PrincipalType targetType,
            @PathVariable long targetId
    ) {
        service.read(principal(), targetType, targetId);
        return ApplicationApiResponse.success(null, traceId());
    }

    @DeleteMapping("/messages/{messageId}")
    public ApplicationApiResponse<Void> delete(@PathVariable long messageId) {
        service.delete(principal(), messageId);
        return ApplicationApiResponse.success(null, traceId());
    }

    @GetMapping("/unread-count")
    public ApplicationApiResponse<ChatViews.UnreadCount> unread() {
        return ApplicationApiResponse.success(service.unread(principal()), traceId());
    }

    private AuthenticatedPrincipal principal() {
        return PrincipalContext.require();
    }

    private String traceId() {
        return UUID.randomUUID().toString();
    }
}
