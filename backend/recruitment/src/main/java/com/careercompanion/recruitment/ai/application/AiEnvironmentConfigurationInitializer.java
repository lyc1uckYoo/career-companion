package com.careercompanion.recruitment.ai.application;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@Profile("identity")
public class AiEnvironmentConfigurationInitializer {

    private final AiConfigService configService;

    public AiEnvironmentConfigurationInitializer(AiConfigService configService) {
        this.configService = configService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void activateProvider() {
        configService.activateEnvironmentProviderIfAvailable();
    }
}
