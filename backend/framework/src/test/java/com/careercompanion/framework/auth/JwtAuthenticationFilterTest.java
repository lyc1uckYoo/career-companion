package com.careercompanion.framework.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationFilterTest {

    private final JwtTokenService jwtTokenService = new JwtTokenService(
            new JwtProperties(
                    "task-0006-filter-secret-at-least-32-bytes",
                    7200,
                    "career-companion"
            )
    );
    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter(jwtTokenService, new ObjectMapper());

    @AfterEach
    void clearContext() {
        PrincipalContext.clear();
    }

    @Test
    void authenticatesAsyncRedispatchesForStreamingRequests() {
        assertThat(filter.shouldNotFilterAsyncDispatch()).isFalse();
    }

    @Test
    void establishesAndAlwaysClearsPrincipalContext() throws Exception {
        AuthenticatedPrincipal principal = new AuthenticatedPrincipal(
                2001L, PrincipalType.ENTERPRISE, "demo", List.of("ENTERPRISE")
        );
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/me");
        request.addHeader("Authorization", "Bearer " + jwtTokenService.issue(principal));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean contextObserved = new AtomicBoolean();

        filter.doFilter(request, response, (filteredRequest, filteredResponse) -> {
            contextObserved.set(principal.equals(PrincipalContext.get()));
        });

        assertThat(contextObserved).isTrue();
        assertThat(PrincipalContext.get()).isNull();
    }

    @Test
    void allowsMissingTokenForPublicRoutesAndClearsStaleContext() throws Exception {
        PrincipalContext.set(new AuthenticatedPrincipal(
                999L, PrincipalType.USER, "stale", List.of("USER")
        ));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainRanWithoutPrincipal = new AtomicBoolean();

        filter.doFilter(request, response, (filteredRequest, filteredResponse) -> {
            chainRanWithoutPrincipal.set(PrincipalContext.get() == null);
        });

        assertThat(chainRanWithoutPrincipal).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(PrincipalContext.get()).isNull();
    }

    @Test
    void rejectsMalformedAuthorizationAndClearsContext() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/health");
        request.addHeader("Authorization", "Basic not-supported");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (filteredRequest, filteredResponse) -> {
            throw new AssertionError("Invalid credential must not reach the chain");
        });

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("AUTH_TOKEN_INVALID");
        assertThat(PrincipalContext.get()).isNull();
    }

    @Test
    void leavesMcpServerCredentialForTheMcpProtocolController()
            throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/mcp");
        request.addHeader(
                "Authorization",
                "Bearer opaque-mcp-server-credential"
        );
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainRanWithoutPrincipal = new AtomicBoolean();

        filter.doFilter(request, response, (filteredRequest, filteredResponse) ->
                chainRanWithoutPrincipal.set(PrincipalContext.get() == null));

        assertThat(chainRanWithoutPrincipal).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }
}
