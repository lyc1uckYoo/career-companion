package com.careercompanion.rag.nana.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.rag.nana.application.NanaConversationService;
import com.careercompanion.rag.nana.application.NanaConversationViews;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/nana/conversations")
@RequirePermission(Permission.IDENTITY_SELF_READ)
@Profile("identity")
@Validated
public class NanaConversationController {

    private static final String UUID_PATTERN =
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-"
                    + "[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";

    private final NanaConversationService service;

    public NanaConversationController(NanaConversationService service) {
        this.service = service;
    }

    @GetMapping
    public NanaApiResponse<NanaConversationViews.ConversationList> list(
            @RequestParam(defaultValue = "30")
            @Min(1)
            @Max(50)
            int limit
    ) {
        return ok(service.conversations(principal(), limit));
    }

    @GetMapping("/{conversationId}/messages")
    public NanaApiResponse<NanaConversationViews.MessageList> messages(
            @PathVariable
            @Pattern(regexp = UUID_PATTERN)
            String conversationId,
            @RequestParam(defaultValue = "100")
            @Min(1)
            @Max(200)
            int limit
    ) {
        return ok(service.messages(
                principal(),
                conversationId,
                limit
        ));
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Void> delete(
            @PathVariable
            @Pattern(regexp = UUID_PATTERN)
            String conversationId
    ) {
        service.delete(principal(), conversationId);
        return ResponseEntity.noContent().build();
    }

    private AuthenticatedPrincipal principal() {
        return PrincipalContext.require();
    }

    private <T> NanaApiResponse<T> ok(T data) {
        return NanaApiResponse.success(
                data,
                UUID.randomUUID().toString()
        );
    }
}
