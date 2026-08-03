package com.careercompanion.framework.auth;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionAuthorizationInterceptorTest {

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearContext() {
        PrincipalContext.clear();
    }

    @Test
    void allowsUnannotatedHandlerWithoutAuthentication() throws Exception {
        PermissionAuthorizationInterceptor interceptor =
                new PermissionAuthorizationInterceptor(principal -> Set.of());
        request.setRequestURI("/non-api/public");

        assertThat(
                interceptor.preHandle(
                        request,
                        response,
                        new HandlerMethod(
                                new PublicController(),
                                PublicController.class.getDeclaredMethod("publicEndpoint")
                        )
                )
        ).isTrue();
    }

    @Test
    void defaultsUnannotatedApiHandlerToDenied() throws Exception {
        PermissionAuthorizationInterceptor interceptor =
                new PermissionAuthorizationInterceptor(principal -> Set.of());
        request.setRequestURI("/api/unannotated");

        assertAuthorizationFailure(
                () -> interceptor.preHandle(
                        request,
                        response,
                        new HandlerMethod(
                                new PublicController(),
                                PublicController.class.getDeclaredMethod("unannotatedApi")
                        )
                ),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );

        PrincipalContext.set(principal());
        assertAuthorizationFailure(
                () -> interceptor.preHandle(
                        request,
                        response,
                        new HandlerMethod(
                                new PublicController(),
                                PublicController.class.getDeclaredMethod("unannotatedApi")
                        )
                ),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
    }

    @Test
    void allowsExplicitPublicApiHandler() throws Exception {
        PermissionAuthorizationInterceptor interceptor =
                new PermissionAuthorizationInterceptor(principal -> Set.of());
        request.setRequestURI("/api/public");

        assertThat(
                interceptor.preHandle(
                        request,
                        response,
                        new HandlerMethod(
                                new PublicController(),
                                PublicController.class.getDeclaredMethod("publicApi")
                        )
                )
        ).isTrue();
    }

    @Test
    void rejectsAnonymousAndWrongPermissionWithStableErrors() throws Exception {
        PermissionAuthorizationInterceptor interceptor =
                new PermissionAuthorizationInterceptor(principal -> Set.of());

        assertAuthorizationFailure(
                () -> interceptor.preHandle(request, response, handler("applicantEndpoint")),
                HttpStatus.UNAUTHORIZED,
                "AUTH_REQUIRED"
        );

        PrincipalContext.set(principal());
        assertAuthorizationFailure(
                () -> interceptor.preHandle(request, response, handler("applicantEndpoint")),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );
    }

    @Test
    void requiresAllClassAndMethodPermissions() throws Exception {
        PrincipalContext.set(principal());
        PermissionAuthorizationInterceptor partial =
                new PermissionAuthorizationInterceptor(principal ->
                        Set.of(Permission.IDENTITY_SELF_READ)
                );
        assertAuthorizationFailure(
                () -> partial.preHandle(request, response, handler("applicantEndpoint")),
                HttpStatus.FORBIDDEN,
                "AUTH_FORBIDDEN"
        );

        PermissionAuthorizationInterceptor complete =
                new PermissionAuthorizationInterceptor(principal ->
                        Set.of(
                                Permission.IDENTITY_SELF_READ,
                                Permission.APPLICANT_SELF_MANAGE
                        )
                );
        assertThat(
                complete.preHandle(request, response, handler("applicantEndpoint"))
        ).isTrue();
    }

    private HandlerMethod handler(String methodName) throws NoSuchMethodException {
        Method method = ProtectedController.class.getDeclaredMethod(methodName);
        return new HandlerMethod(new ProtectedController(), method);
    }

    private AuthenticatedPrincipal principal() {
        return new AuthenticatedPrincipal(
                1001L,
                PrincipalType.USER,
                "applicant",
                List.of("USER")
        );
    }

    private void assertAuthorizationFailure(
            org.assertj.core.api.ThrowableAssert.ThrowingCallable callable,
            HttpStatus status,
            String code
    ) {
        assertThatThrownBy(callable)
                .isInstanceOfSatisfying(AuthorizationException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(status);
                    assertThat(exception.code()).isEqualTo(code);
                });
    }

    @RequirePermission(Permission.IDENTITY_SELF_READ)
    private static class ProtectedController {

        @RequirePermission(Permission.APPLICANT_SELF_MANAGE)
        public void applicantEndpoint() {
        }
    }

    private static class PublicController {

        public void publicEndpoint() {
        }

        public void unannotatedApi() {
        }

        @PublicEndpoint
        public void publicApi() {
        }
    }
}
