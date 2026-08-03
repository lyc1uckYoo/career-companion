package com.careercompanion.framework.auth;

public final class PrincipalContext {

    private static final ThreadLocal<AuthenticatedPrincipal> CURRENT = new ThreadLocal<>();

    private PrincipalContext() {
    }

    public static void set(AuthenticatedPrincipal principal) {
        CURRENT.set(principal);
    }

    public static AuthenticatedPrincipal get() {
        return CURRENT.get();
    }

    public static AuthenticatedPrincipal require() {
        AuthenticatedPrincipal principal = CURRENT.get();
        if (principal == null) {
            throw new IllegalStateException("Authenticated principal is not available");
        }
        return principal;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
