package com.careercompanion.recruitment.ai.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.ai.application.AiConfigService;
import com.careercompanion.recruitment.ai.application.AiViews;
import com.careercompanion.recruitment.operations.log.OperationLogEntry;
import com.careercompanion.recruitment.operations.log.OperationLogRecorder;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("identity")
@RequirePermission(Permission.ADMIN_AI_MANAGE)
@RequestMapping("/api/admin/ai")
public class AdminAiConfigController {

    private final AiConfigService service;
    private final OperationLogRecorder logs;

    public AdminAiConfigController(
            AiConfigService service,
            OperationLogRecorder logs
    ) {
        this.service = service;
        this.logs = logs;
    }

    @GetMapping("/config")
    public AiViews.Configuration configuration() {
        return service.configuration();
    }

    @PostMapping("/config")
    public AiViews.ModelConfig save(
            @Valid @RequestBody AiRequests.SaveConfig request
    ) {
        return audited(
                "AI_CONFIG_SAVE",
                () -> service.save(
                        request.provider(),
                        request.modelName(),
                        request.baseUrl(),
                        request.apiKey(),
                        request.enabled()
                )
        );
    }

    @PostMapping("/test")
    public AiViews.TestResult test(
            @Valid @RequestBody AiRequests.TestConfig request
    ) {
        return audited(
                "AI_CONFIG_TEST",
                () -> service.test(
                        request.provider(),
                        request.modelName(),
                        request.message()
                )
        );
    }

    private <T> T audited(String action, Operation<T> operation) {
        long actorId = PrincipalContext.require().principalId();
        long started = System.nanoTime();
        String traceId = UUID.randomUUID().toString();
        try {
            T result = operation.run();
            logs.record(OperationLogEntry.success(
                    "ADMIN", actorId, "AI_CONFIG", action,
                    "AI_MODEL_CONFIG", null, started, traceId
            ));
            return result;
        }
        catch (ApiException exception) {
            logs.record(OperationLogEntry.failure(
                    "ADMIN", actorId, "AI_CONFIG", action,
                    "AI_MODEL_CONFIG", null, exception.code(), started, traceId
            ));
            throw exception;
        }
    }

    @FunctionalInterface
    private interface Operation<T> {
        T run();
    }
}
