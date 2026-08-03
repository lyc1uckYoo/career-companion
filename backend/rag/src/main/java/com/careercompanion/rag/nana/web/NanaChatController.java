package com.careercompanion.rag.nana.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.rag.nana.application.NanaChatService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/nana/chat")
@RequirePermission(Permission.IDENTITY_SELF_READ)
@Profile("identity")
@Validated
public class NanaChatController {

    private final NanaChatService service;

    public NanaChatController(NanaChatService service) {
        this.service = service;
    }

    @PostMapping("/stream")
    public SseEmitter stream(@Valid @RequestBody NanaChatRequest request) {
        return service.stream(principal(), request);
    }

    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Void> cancel(
            @PathVariable
            @Pattern(regexp =
                    "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
            String taskId
    ) {
        service.cancel(principal(), taskId);
        return ResponseEntity.noContent().build();
    }

    private AuthenticatedPrincipal principal() {
        return PrincipalContext.require();
    }
}
