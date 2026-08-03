package com.careercompanion.recruitment.operations.traffic;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@Profile("identity")
public class ApiRateLimitConfiguration implements WebMvcConfigurer {

    private final ApiRateLimitInterceptor interceptor;

    public ApiRateLimitConfiguration(
            StringRedisTemplate redis,
            @Value("${career-companion.traffic.api-limit:120}") int limit,
            @Value("${career-companion.traffic.api-window-seconds:60}")
            int windowSeconds,
            @Value("${career-companion.traffic.key-prefix:cc:rate}")
            String keyPrefix
    ) {
        this.interceptor = new ApiRateLimitInterceptor(
                redis, limit, windowSeconds, keyPrefix);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor)
                .addPathPatterns("/api/**")
                .order(100);
    }
}
