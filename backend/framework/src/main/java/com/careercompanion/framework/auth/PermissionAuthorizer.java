package com.careercompanion.framework.auth;

import java.util.Set;

public interface PermissionAuthorizer {

    Set<Permission> permissionsFor(AuthenticatedPrincipal principal);
}
