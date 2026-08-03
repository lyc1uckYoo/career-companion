package com.careercompanion.recruitment.operations.traffic;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.web.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

public class ApiRateLimitInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ApiRateLimitInterceptor.class);
    private static final DefaultRedisScript<Long> INCREMENT_SCRIPT =
            new DefaultRedisScript<>("""
                    local current = redis.call('INCR', KEYS[1])
                    if current == 1 then
                        redis.call('EXPIRE', KEYS[1], ARGV[1])
                    end
                    return current
                    """, Long.class);

    private final StringRedisTemplate redis;
    private final int limit;
    private final int windowSeconds;
    private final String keyPrefix;

    public ApiRateLimitInterceptor(
            StringRedisTemplate redis,
            int limit,
            int windowSeconds,
            String keyPrefix
    ) {
        this.redis = redis;
        this.limit = Math.max(0, limit);
        this.windowSeconds = Math.max(1, windowSeconds);
        this.keyPrefix = keyPrefix;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler
    ) {
        if (limit == 0 || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        Long current;
        try {
            current = redis.execute(
                    INCREMENT_SCRIPT,
                    List.of(key(request)),
                    String.valueOf(windowSeconds)
            );
        }
        catch (RuntimeException exception) {
            LOGGER.warn("API rate limiter unavailable; request allowed");
            return true;
        }
        if (current == null) {
            return true;
        }
        response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
        response.setHeader(
                "X-RateLimit-Remaining",
                String.valueOf(Math.max(0, limit - current))
        );
        if (current > limit) {
            response.setHeader("Retry-After", String.valueOf(windowSeconds));
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "API_RATE_LIMITED",
                    "Too many requests",
                    Map.of(
                            "limit", limit,
                            "windowSeconds", windowSeconds
                    )
            );
        }
        return true;
    }

    private String key(HttpServletRequest request) {
        AuthenticatedPrincipal principal = PrincipalContext.get();
        String actor = principal == null
                ? "ip:" + request.getRemoteAddr()
                : principal.principalType().name().toLowerCase()
                        + ":" + principal.principalId();
        Object pattern = request.getAttribute(
                HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String route = request.getMethod() + ":"
                + (pattern == null ? request.getRequestURI() : pattern);
        String encodedRoute = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(route.getBytes(StandardCharsets.UTF_8));
        return keyPrefix + ":" + actor + ":" + encodedRoute;
    }
}
