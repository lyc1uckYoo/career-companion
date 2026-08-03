package com.careercompanion.recruitment.auth.application;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.auth.persistence.AccountCredential;
import com.careercompanion.recruitment.auth.persistence.AccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DatabasePermissionAuthorizerTest {

    @Mock
    private AccountRepository accountRepository;

    @Test
    void grantsApplicantAndEnterprisePermissionsByCurrentStatus() {
        DatabasePermissionAuthorizer authorizer =
                new DatabasePermissionAuthorizer(accountRepository);

        assertPermissions(
                authorizer,
                account(PrincipalType.USER, "ACTIVE", "USER", false),
                Permission.IDENTITY_SELF_READ,
                Permission.APPLICANT_SELF_MANAGE,
                Permission.COMMUNITY_USE,
                Permission.CHAT_USE
        );
        assertPermissions(
                authorizer,
                account(PrincipalType.ENTERPRISE, "PENDING_REVIEW", "ENTERPRISE", false),
                Permission.IDENTITY_SELF_READ,
                Permission.ENTERPRISE_PROFILE_MANAGE
        );
        assertPermissions(
                authorizer,
                account(PrincipalType.ENTERPRISE, "ACTIVE", "ENTERPRISE", false),
                Permission.IDENTITY_SELF_READ,
                Permission.ENTERPRISE_PROFILE_MANAGE,
                Permission.ENTERPRISE_JOB_MANAGE,
                Permission.CHAT_USE
        );
    }

    @Test
    void splitsAdminAndSuperAdminPermissionsUsingDatabaseRole() {
        DatabasePermissionAuthorizer authorizer =
                new DatabasePermissionAuthorizer(accountRepository);

        assertPermissions(
                authorizer,
                account(PrincipalType.ADMIN, "ACTIVE", "ADMIN", false),
                Permission.IDENTITY_SELF_READ,
                Permission.ADMIN_ENTERPRISE_REVIEW,
                Permission.ADMIN_JOB_REVIEW,
                Permission.ADMIN_NOTIFICATION_MANAGE,
                Permission.ADMIN_OPERATIONS_READ,
                Permission.ADMIN_AI_MANAGE
        );
        assertPermissions(
                authorizer,
                account(PrincipalType.ADMIN, "ACTIVE", "SUPER_ADMIN", false),
                Permission.IDENTITY_SELF_READ,
                Permission.ADMIN_ENTERPRISE_REVIEW,
                Permission.ADMIN_JOB_REVIEW,
                Permission.ADMIN_NOTIFICATION_MANAGE,
                Permission.ADMIN_OPERATIONS_READ,
                Permission.ADMIN_AI_MANAGE,
                Permission.ADMIN_ACCOUNT_MANAGE
        );
    }

    @Test
    void deniesMissingDisabledResetRequiredAndUnknownAdminRole() {
        DatabasePermissionAuthorizer authorizer =
                new DatabasePermissionAuthorizer(accountRepository);
        AuthenticatedPrincipal principal = principal(PrincipalType.USER);

        when(accountRepository.findById(PrincipalType.USER, 1001L)).thenReturn(null);
        assertThat(authorizer.permissionsFor(principal)).isEmpty();

        assertPermissions(
                authorizer,
                account(PrincipalType.USER, "DISABLED", "USER", false)
        );
        assertPermissions(
                authorizer,
                account(PrincipalType.USER, "ACTIVE", "USER", true)
        );
        assertPermissions(
                authorizer,
                account(PrincipalType.ADMIN, "DISABLED", "ADMIN", false)
        );
        assertPermissions(
                authorizer,
                account(PrincipalType.ADMIN, "ACTIVE", "UNRECOGNIZED", false)
        );
    }

    private void assertPermissions(
            DatabasePermissionAuthorizer authorizer,
            AccountCredential account,
            Permission... expected
    ) {
        AuthenticatedPrincipal principal = principal(account.principalType());
        when(accountRepository.findById(account.principalType(), account.id())).thenReturn(account);

        assertThat(authorizer.permissionsFor(principal))
                .containsExactlyInAnyOrder(expected);
    }

    private AuthenticatedPrincipal principal(PrincipalType principalType) {
        return new AuthenticatedPrincipal(
                1001L,
                principalType,
                "principal",
                List.of("TOKEN_ROLE_MUST_NOT_AUTHORIZE")
        );
    }

    private AccountCredential account(
            PrincipalType principalType,
            String status,
            String roleCode,
            boolean resetRequired
    ) {
        return new AccountCredential(
                1001L,
                principalType,
                "database-account",
                "hash",
                "BCRYPT",
                status,
                roleCode,
                0,
                resetRequired
        );
    }
}
