package com.careercompanion.recruitment.auth.application;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.JwtTokenService;
import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.auth.persistence.AccountCredential;
import com.careercompanion.recruitment.auth.persistence.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private CredentialVerifier credentialVerifier;
    @Mock
    private JwtTokenService jwtTokenService;

    private AuthenticationService authenticationService;

    @BeforeEach
    void setUp() {
        authenticationService = new AuthenticationService(
                accountRepository,
                credentialVerifier,
                jwtTokenService
        );
    }

    @Test
    void logsInActiveBcryptAccountWithUnifiedPrincipal() {
        AccountCredential credential = account(PrincipalType.ADMIN, "BCRYPT", "ACTIVE", false);
        when(accountRepository.findByUsername(PrincipalType.ADMIN, "demo")).thenReturn(credential);
        when(credentialVerifier.matchesBcrypt("correct", "stored")).thenReturn(true);
        when(jwtTokenService.issue(any(AuthenticatedPrincipal.class))).thenReturn("token");
        when(jwtTokenService.ttlSeconds()).thenReturn(7200L);

        LoginResult result = authenticationService.login(PrincipalType.ADMIN, " demo ", "correct");

        assertThat(result.accessToken()).isEqualTo("token");
        assertThat(result.principal().principalType()).isEqualTo(PrincipalType.ADMIN);
        assertThat(result.principal().roles()).containsExactly("ADMIN");
    }

    @Test
    void rejectsUnknownUserAndWrongPasswordWithSameCode() {
        when(accountRepository.findByUsername(PrincipalType.USER, "missing")).thenReturn(null);

        assertAuthenticationFailure(
                () -> authenticationService.login(PrincipalType.USER, "missing", "secret"),
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS"
        );

        AccountCredential credential = account(PrincipalType.USER, "BCRYPT", "ACTIVE", false);
        when(accountRepository.findByUsername(PrincipalType.USER, "demo")).thenReturn(credential);
        when(credentialVerifier.matchesBcrypt("wrong", "stored")).thenReturn(false);

        assertAuthenticationFailure(
                () -> authenticationService.login(PrincipalType.USER, "demo", "wrong"),
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS"
        );
    }

    @Test
    void allowsPendingEnterpriseToLogin() {
        when(accountRepository.findByUsername(PrincipalType.ENTERPRISE, "pending"))
                .thenReturn(account(PrincipalType.ENTERPRISE, "BCRYPT", "PENDING_REVIEW", false));
        when(credentialVerifier.matchesBcrypt("password", "stored")).thenReturn(true);
        when(jwtTokenService.issue(any(AuthenticatedPrincipal.class))).thenReturn("token");

        LoginResult result = authenticationService.login(
                PrincipalType.ENTERPRISE, "pending", "password"
        );

        assertThat(result.accessToken()).isEqualTo("token");
        assertThat(result.principal().principalType()).isEqualTo(PrincipalType.ENTERPRISE);
    }

    @Test
    void rejectsDisabledAndResetRequiredAccounts() {
        when(accountRepository.findByUsername(PrincipalType.USER, "disabled"))
                .thenReturn(account(PrincipalType.USER, "BCRYPT", "DISABLED", false));
        assertAuthenticationFailure(
                () -> authenticationService.login(PrincipalType.USER, "disabled", "password"),
                HttpStatus.FORBIDDEN,
                "AUTH_ACCOUNT_DISABLED"
        );

        when(accountRepository.findByUsername(PrincipalType.USER, "reset"))
                .thenReturn(account(PrincipalType.USER, "BCRYPT", "ACTIVE", true));
        assertAuthenticationFailure(
                () -> authenticationService.login(PrincipalType.USER, "reset", "password"),
                HttpStatus.FORBIDDEN,
                "AUTH_PASSWORD_RESET_REQUIRED"
        );
    }

    @Test
    void upgradesMatchingLegacyMd5BeforeIssuingToken() {
        AccountCredential credential = account(PrincipalType.USER, "LEGACY_MD5", "ACTIVE", false);
        when(accountRepository.findByUsername(PrincipalType.USER, "demo")).thenReturn(credential);
        when(credentialVerifier.matchesLegacyMd5("legacy", "stored")).thenReturn(true);
        when(credentialVerifier.bcrypt("legacy")).thenReturn("bcrypt");
        when(accountRepository.upgradeLegacyPassword(credential, "bcrypt")).thenReturn(1);
        when(jwtTokenService.issue(any(AuthenticatedPrincipal.class))).thenReturn("token");

        authenticationService.login(PrincipalType.USER, "demo", "legacy");

        verify(accountRepository).upgradeLegacyPassword(credential, "bcrypt");
    }

    @Test
    void acceptsConcurrentLegacyUpgradeOnlyWhenReloadedBcryptMatches() {
        AccountCredential legacy = account(PrincipalType.USER, "LEGACY_MD5", "ACTIVE", false);
        AccountCredential upgraded = new AccountCredential(
                legacy.id(), legacy.principalType(), legacy.username(), "new-bcrypt",
                "BCRYPT", legacy.status(), legacy.roleCode(), legacy.version() + 1, false
        );
        when(accountRepository.findByUsername(PrincipalType.USER, "demo")).thenReturn(legacy);
        when(credentialVerifier.matchesLegacyMd5("legacy", "stored")).thenReturn(true);
        when(credentialVerifier.bcrypt("legacy")).thenReturn("candidate");
        when(accountRepository.upgradeLegacyPassword(legacy, "candidate")).thenReturn(0);
        when(accountRepository.findById(PrincipalType.USER, 1001L)).thenReturn(upgraded);
        when(credentialVerifier.matchesBcrypt("legacy", "new-bcrypt")).thenReturn(true);
        when(jwtTokenService.issue(any(AuthenticatedPrincipal.class))).thenReturn("token");

        authenticationService.login(PrincipalType.USER, "demo", "legacy");

        verify(accountRepository).findById(PrincipalType.USER, 1001L);
    }

    @Test
    void wrongLegacyPasswordNeverUpdatesDatabase() {
        AccountCredential credential = account(PrincipalType.USER, "LEGACY_MD5", "ACTIVE", false);
        when(accountRepository.findByUsername(PrincipalType.USER, "demo")).thenReturn(credential);
        when(credentialVerifier.matchesLegacyMd5("wrong", "stored")).thenReturn(false);

        assertAuthenticationFailure(
                () -> authenticationService.login(PrincipalType.USER, "demo", "wrong"),
                HttpStatus.UNAUTHORIZED,
                "AUTH_INVALID_CREDENTIALS"
        );
        verify(accountRepository, never()).upgradeLegacyPassword(eq(credential), any());
    }

    private AccountCredential account(
            PrincipalType principalType,
            String algorithm,
            String status,
            boolean resetRequired
    ) {
        String role = principalType == PrincipalType.ADMIN ? "ADMIN" : principalType.name();
        return new AccountCredential(
                1001L,
                principalType,
                "demo",
                "stored",
                algorithm,
                status,
                role,
                0,
                resetRequired
        );
    }

    private void assertAuthenticationFailure(
            org.assertj.core.api.ThrowableAssert.ThrowingCallable callable,
            HttpStatus status,
            String code
    ) {
        assertThatThrownBy(callable)
                .isInstanceOfSatisfying(AuthenticationException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(status);
                    assertThat(exception.code()).isEqualTo(code);
                });
    }
}
