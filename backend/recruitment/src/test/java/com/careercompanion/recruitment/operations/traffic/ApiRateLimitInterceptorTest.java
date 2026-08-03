package com.careercompanion.recruitment.operations.traffic;

import com.careercompanion.framework.web.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApiRateLimitInterceptorTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final ApiRateLimitInterceptor interceptor =
            new ApiRateLimitInterceptor(redis, 2, 60, "cc:rate");

    @Test
    void allowsRequestWithinRedisWindow() {
        when(redis.execute(
                org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),
                anyList(),
                any()
        )).thenReturn(1L);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(
                request(), response, new Object());

        assertThat(allowed).isTrue();
        assertThat(response.getHeader("X-RateLimit-Remaining"))
                .isEqualTo("1");
    }

    @Test
    void rejectsRequestAboveRedisWindowLimit() {
        when(redis.execute(
                org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),
                anyList(),
                any()
        )).thenReturn(3L);

        assertThatThrownBy(() -> interceptor.preHandle(
                request(), new MockHttpServletResponse(), new Object()))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(
                        ((ApiException) exception).code())
                        .isEqualTo("API_RATE_LIMITED"));
    }

    @Test
    void allowsRequestWhenRedisIsUnavailable() {
        when(redis.execute(
                org.mockito.ArgumentMatchers.<RedisScript<Long>>any(),
                anyList(),
                any()
        )).thenThrow(new IllegalStateException("redis offline"));

        assertThat(interceptor.preHandle(
                request(), new MockHttpServletResponse(), new Object()))
                .isTrue();
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/jobs/42");
        request.setRemoteAddr("127.0.0.1");
        request.setAttribute(
                HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE,
                "/api/jobs/{id}"
        );
        return request;
    }
}
