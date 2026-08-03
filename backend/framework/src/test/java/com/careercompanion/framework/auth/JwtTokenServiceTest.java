package com.careercompanion.framework.auth;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTest {

    private static final String SECRET = "task-0006-test-secret-at-least-32-bytes";
    private static final Instant NOW = Instant.parse("2026-07-27T08:00:00Z");

    @Test
    void issuesAndParsesUnifiedClaims() {
        JwtTokenService service = serviceAt(NOW, 7200);
        AuthenticatedPrincipal source = new AuthenticatedPrincipal(
                1001L, PrincipalType.USER, "demo", List.of("USER")
        );

        AuthenticatedPrincipal parsed = service.parse(service.issue(source));

        assertThat(parsed).isEqualTo(source);
        assertThat(service.ttlSeconds()).isEqualTo(7200);
    }

    @Test
    void rejectsTamperedToken() {
        JwtTokenService service = serviceAt(NOW, 7200);
        String token = service.issue(new AuthenticatedPrincipal(
                1001L, PrincipalType.USER, "demo", List.of("USER")
        ));
        String tampered = token.substring(0, token.length() - 1)
                + (token.endsWith("a") ? "b" : "a");

        assertThatThrownBy(() -> service.parse(tampered))
                .isInstanceOf(JwtTokenException.class);
    }

    @Test
    void rejectsExpiredToken() {
        JwtTokenService issuer = serviceAt(NOW, 1);
        String token = issuer.issue(new AuthenticatedPrincipal(
                3001L, PrincipalType.ADMIN, "admin", List.of("ADMIN")
        ));
        JwtTokenService verifier = serviceAt(NOW.plusSeconds(2), 1);

        assertThatThrownBy(() -> verifier.parse(token))
                .isInstanceOf(JwtTokenException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void rejectsShortSecret() {
        JwtProperties properties = new JwtProperties("too-short", 7200, "career-companion");

        assertThatThrownBy(() -> new JwtTokenService(properties))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32");
    }

    private JwtTokenService serviceAt(Instant instant, long ttlSeconds) {
        return new JwtTokenService(
                new JwtProperties(SECRET, ttlSeconds, "career-companion"),
                Clock.fixed(instant, ZoneOffset.UTC)
        );
    }
}
