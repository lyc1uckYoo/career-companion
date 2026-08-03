package com.careercompanion.recruitment.chat.websocket;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;

import java.security.Principal;

public record ChatSocketPrincipal(AuthenticatedPrincipal authenticated) implements Principal {
    @Override
    public String getName() {
        return key(authenticated);
    }

    public static String key(AuthenticatedPrincipal principal) {
        return principal.principalType().name() + ":" + principal.principalId();
    }
}
