package com.careercompanion.foundation;

import com.careercompanion.framework.auth.PublicEndpoint;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    @PublicEndpoint
    public HealthResponse health() {
        return new HealthResponse("UP", "career-companion");
    }

    public record HealthResponse(String status, String application) {
    }
}
