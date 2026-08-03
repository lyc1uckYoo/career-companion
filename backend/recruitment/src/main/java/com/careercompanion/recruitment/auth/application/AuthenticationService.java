package com.careercompanion.recruitment.auth.application;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.JwtTokenService;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.auth.persistence.AccountCredential;
import com.careercompanion.recruitment.auth.persistence.AccountRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Profile("identity")
public class AuthenticationService {

    private static final String BCRYPT = "BCRYPT";
    private static final String LEGACY_MD5 = "LEGACY_MD5";
    private static final String DUMMY_BCRYPT_HASH =
            "$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS";

    private final AccountRepository accountRepository;
    private final CredentialVerifier credentialVerifier;
    private final JwtTokenService jwtTokenService;

    public AuthenticationService(
            AccountRepository accountRepository,
            CredentialVerifier credentialVerifier,
            JwtTokenService jwtTokenService
    ) {
        this.accountRepository = accountRepository;
        this.credentialVerifier = credentialVerifier;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional
    public LoginResult login(PrincipalType principalType, String username, String password) {
        String normalizedUsername = username.trim();
        AccountCredential credential = accountRepository.findByUsername(principalType, normalizedUsername);
        if (credential == null) {
            credentialVerifier.matchesBcrypt(password, DUMMY_BCRYPT_HASH);
            throw AuthenticationException.invalidCredentials();
        }
        if (credential.passwordResetRequired()) {
            throw AuthenticationException.passwordResetRequired();
        }
        if (!canAuthenticate(credential)) {
            throw AuthenticationException.accountDisabled();
        }

        verifyAndUpgradePassword(credential, password);

        AuthenticatedPrincipal principal = new AuthenticatedPrincipal(
                credential.id(),
                credential.principalType(),
                credential.username(),
                List.of(credential.roleCode())
        );
        return new LoginResult(
                jwtTokenService.issue(principal),
                "Bearer",
                jwtTokenService.ttlSeconds(),
                principal
        );
    }

    private boolean canAuthenticate(AccountCredential credential) {
        return "ACTIVE".equals(credential.status())
                || (credential.principalType() == PrincipalType.ENTERPRISE
                && "PENDING_REVIEW".equals(credential.status()));
    }

    private void verifyAndUpgradePassword(AccountCredential credential, String rawPassword) {
        if (BCRYPT.equals(credential.passwordAlgorithm())) {
            if (!credentialVerifier.matchesBcrypt(rawPassword, credential.passwordHash())) {
                throw AuthenticationException.invalidCredentials();
            }
            return;
        }
        if (!LEGACY_MD5.equals(credential.passwordAlgorithm())
                || !credentialVerifier.matchesLegacyMd5(rawPassword, credential.passwordHash())) {
            throw AuthenticationException.invalidCredentials();
        }

        String bcryptHash = credentialVerifier.bcrypt(rawPassword);
        int updated = accountRepository.upgradeLegacyPassword(credential, bcryptHash);
        if (updated == 1) {
            return;
        }
        AccountCredential current = accountRepository.findById(credential.principalType(), credential.id());
        if (current == null
                || !BCRYPT.equals(current.passwordAlgorithm())
                || !credentialVerifier.matchesBcrypt(rawPassword, current.passwordHash())) {
            throw AuthenticationException.invalidCredentials();
        }
    }
}
