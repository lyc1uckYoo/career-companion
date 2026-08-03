package com.careercompanion.framework.auth;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@Profile("identity")
public class AuthorizationConfiguration implements WebMvcConfigurer {

    private final PermissionAuthorizationInterceptor interceptor;

    public AuthorizationConfiguration(PermissionAuthorizer permissionAuthorizer) {
        this.interceptor = new PermissionAuthorizationInterceptor(permissionAuthorizer);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor);
    }
}
