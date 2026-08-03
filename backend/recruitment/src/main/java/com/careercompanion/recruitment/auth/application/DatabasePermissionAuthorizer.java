package com.careercompanion.recruitment.auth.application;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PermissionAuthorizer;
import com.careercompanion.recruitment.auth.persistence.AccountCredential;
import com.careercompanion.recruitment.auth.persistence.AccountRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Set;

@Service
@Profile("identity")
public class DatabasePermissionAuthorizer implements PermissionAuthorizer {

    private static final String ACTIVE = "ACTIVE";
    private static final String PENDING_REVIEW = "PENDING_REVIEW";
    private static final String ADMIN = "ADMIN";
    private static final String SUPER_ADMIN = "SUPER_ADMIN";

    private final AccountRepository accountRepository;

    public DatabasePermissionAuthorizer(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Permission> permissionsFor(AuthenticatedPrincipal principal) {
        AccountCredential account = accountRepository.findById(
                principal.principalType(),
                principal.principalId()
        );
        if (account == null || account.passwordResetRequired()) {
            return Set.of();
        }

        EnumSet<Permission> permissions = EnumSet.noneOf(Permission.class);
        switch (account.principalType()) {
            case USER -> grantApplicantPermissions(account, permissions);
            case ENTERPRISE -> grantEnterprisePermissions(account, permissions);
            case ADMIN -> grantAdminPermissions(account, permissions);
        }
        return Set.copyOf(permissions);
    }

    private void grantApplicantPermissions(
            AccountCredential account,
            Set<Permission> permissions
    ) {
        if (ACTIVE.equals(account.status())) {
            permissions.add(Permission.IDENTITY_SELF_READ);
            permissions.add(Permission.APPLICANT_SELF_MANAGE);
            permissions.add(Permission.COMMUNITY_USE);
            permissions.add(Permission.CHAT_USE);
        }
    }

    private void grantEnterprisePermissions(
            AccountCredential account,
            Set<Permission> permissions
    ) {
        if (!ACTIVE.equals(account.status()) && !PENDING_REVIEW.equals(account.status())) {
            return;
        }
        permissions.add(Permission.IDENTITY_SELF_READ);
        permissions.add(Permission.ENTERPRISE_PROFILE_MANAGE);
        if (ACTIVE.equals(account.status())) {
            permissions.add(Permission.ENTERPRISE_JOB_MANAGE);
            permissions.add(Permission.CHAT_USE);
        }
    }

    private void grantAdminPermissions(
            AccountCredential account,
            Set<Permission> permissions
    ) {
        if (!ACTIVE.equals(account.status())) {
            return;
        }
        if (!ADMIN.equals(account.roleCode())
                && !SUPER_ADMIN.equals(account.roleCode())) {
            return;
        }
        permissions.add(Permission.IDENTITY_SELF_READ);
        permissions.add(Permission.ADMIN_ENTERPRISE_REVIEW);
        permissions.add(Permission.ADMIN_JOB_REVIEW);
        permissions.add(Permission.ADMIN_NOTIFICATION_MANAGE);
        permissions.add(Permission.ADMIN_OPERATIONS_READ);
        permissions.add(Permission.ADMIN_AI_MANAGE);
        if (SUPER_ADMIN.equals(account.roleCode())) {
            permissions.add(Permission.ADMIN_ACCOUNT_MANAGE);
        }
    }
}
