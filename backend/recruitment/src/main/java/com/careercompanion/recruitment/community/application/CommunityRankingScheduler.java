package com.careercompanion.recruitment.community.application;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
@Profile("identity")
public class CommunityRankingScheduler {

    private final CommunityService service;

    public CommunityRankingScheduler(CommunityService service) {
        this.service = service;
    }

    @Scheduled(fixedDelayString = "PT30M", initialDelayString = "PT2M")
    public void refresh() {
        service.refreshRanks();
    }
}
