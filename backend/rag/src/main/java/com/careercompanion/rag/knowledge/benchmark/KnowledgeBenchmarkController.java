package com.careercompanion.rag.knowledge.benchmark;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("benchmark")
@RequestMapping("/api/knowledge/benchmarks")
@RequirePermission(Permission.IDENTITY_SELF_READ)
public class KnowledgeBenchmarkController {

    private final KnowledgeBenchmarkService service;

    public KnowledgeBenchmarkController(
            KnowledgeBenchmarkService service
    ) {
        this.service = service;
    }

    @PostMapping("/retrieve")
    public KnowledgeBenchmarkService.Response retrieve(
            @Valid @RequestBody KnowledgeBenchmarkService.Request request
    ) {
        return service.evaluate(PrincipalContext.require(), request);
    }
}
