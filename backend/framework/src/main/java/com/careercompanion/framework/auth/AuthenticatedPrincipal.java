package com.careercompanion.framework.auth;

import java.util.List;

public record AuthenticatedPrincipal(
        long principalId,
        PrincipalType principalType,
        String username,
        List<String> roles
) {
    public AuthenticatedPrincipal {
        roles = List.copyOf(roles);
    }
}
