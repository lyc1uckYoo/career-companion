package com.careercompanion.recruitment.account.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("identity")
@EnableConfigurationProperties(VerificationProperties.class)
public class VerificationConfiguration {
}
