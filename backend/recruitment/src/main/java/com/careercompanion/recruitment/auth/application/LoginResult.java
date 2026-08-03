package com.careercompanion.recruitment.auth.application;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;

public record LoginResult(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        AuthenticatedPrincipal principal
) {
}
