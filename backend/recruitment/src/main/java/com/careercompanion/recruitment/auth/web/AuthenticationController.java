package com.careercompanion.recruitment.auth.web;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PermissionAuthorizer;
import com.careercompanion.framework.auth.PrincipalContext;
import com.careercompanion.framework.auth.PublicEndpoint;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.auth.application.AuthenticationService;
import com.careercompanion.recruitment.auth.application.LoginResult;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;

@RestController
@Profile("identity")
@RequestMapping("/api/auth")
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final PermissionAuthorizer permissionAuthorizer;

    public AuthenticationController(
            AuthenticationService authenticationService,
            PermissionAuthorizer permissionAuthorizer
    ) {
        this.authenticationService = authenticationService;
        this.permissionAuthorizer = permissionAuthorizer;
    }

    @PostMapping("/login")
    @PublicEndpoint
    public LoginResult login(@Valid @RequestBody LoginRequest request) {
        return authenticationService.login(
                request.principalType(),
                request.username(),
                request.password()
        );
    }

    @GetMapping("/me")
    @RequirePermission(Permission.IDENTITY_SELF_READ)
    public AuthenticatedPrincipal me() {
        return PrincipalContext.require();
    }

    @GetMapping("/permissions")
    @RequirePermission(Permission.IDENTITY_SELF_READ)
    public PermissionResponse permissions() {
        AuthenticatedPrincipal principal = PrincipalContext.require();
        return new PermissionResponse(
                permissionAuthorizer.permissionsFor(principal).stream()
                        .map(Permission::name)
                        .sorted(Comparator.naturalOrder())
                        .toList()
        );
    }
}
