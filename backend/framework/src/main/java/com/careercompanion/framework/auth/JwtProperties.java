package com.careercompanion.framework.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "career-companion.security.jwt")
public record JwtProperties(
        String secret,
        long ttlSeconds,
        String issuer
) {
}
