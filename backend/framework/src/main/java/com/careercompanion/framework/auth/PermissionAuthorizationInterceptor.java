package com.careercompanion.framework.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

public class PermissionAuthorizationInterceptor implements HandlerInterceptor {

    private final PermissionAuthorizer permissionAuthorizer;

    public PermissionAuthorizationInterceptor(PermissionAuthorizer permissionAuthorizer) {
        this.permissionAuthorizer = permissionAuthorizer;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler
    ) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        Set<Permission> required = requiredPermissions(handlerMethod);
        boolean publicEndpoint = isPublicEndpoint(handlerMethod);
        if (publicEndpoint && !required.isEmpty()) {
            throw new IllegalStateException(
                    "Endpoint cannot be both public and permission protected"
            );
        }
        if (publicEndpoint || (required.isEmpty() && !isApiRequest(request))) {
            return true;
        }

        AuthenticatedPrincipal principal = PrincipalContext.get();
        if (principal == null) {
            throw AuthorizationException.authenticationRequired();
        }
        if (required.isEmpty()) {
            throw AuthorizationException.forbidden();
        }

        Set<Permission> granted = permissionAuthorizer.permissionsFor(principal);
        if (!granted.containsAll(required)) {
            throw AuthorizationException.forbidden();
        }
        return true;
    }

    private boolean isApiRequest(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        return "/api".equals(requestUri) || requestUri.startsWith("/api/");
    }

    private boolean isPublicEndpoint(HandlerMethod handlerMethod) {
        return AnnotatedElementUtils.hasAnnotation(
                handlerMethod.getBeanType(),
                PublicEndpoint.class
        ) || AnnotatedElementUtils.hasAnnotation(
                handlerMethod.getMethod(),
                PublicEndpoint.class
        );
    }

    private Set<Permission> requiredPermissions(HandlerMethod handlerMethod) {
        EnumSet<Permission> required = EnumSet.noneOf(Permission.class);
        addPermissions(
                required,
                AnnotatedElementUtils.findMergedAnnotation(
                        handlerMethod.getBeanType(),
                        RequirePermission.class
                )
        );
        addPermissions(
                required,
                AnnotatedElementUtils.findMergedAnnotation(
                        handlerMethod.getMethod(),
                        RequirePermission.class
                )
        );
        return required;
    }

    private void addPermissions(
            Set<Permission> required,
            RequirePermission annotation
    ) {
        if (annotation != null) {
            required.addAll(Arrays.asList(annotation.value()));
        }
    }
}
