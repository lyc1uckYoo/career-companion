package com.careercompanion.recruitment.auth.application;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class CredentialVerifierTest {

    private final CredentialVerifier verifier =
            new CredentialVerifier(new BCryptPasswordEncoder(4));

    @Test
    void verifiesBcryptAndRejectsWrongPassword() {
        String hash = verifier.bcrypt("LocalDemo123!");

        assertThat(verifier.matchesBcrypt("LocalDemo123!", hash)).isTrue();
        assertThat(verifier.matchesBcrypt("wrong", hash)).isFalse();
    }

    @Test
    void verifiesLegacyMd5WithoutAcceptingWrongPassword() {
        assertThat(verifier.matchesLegacyMd5(
                "legacy-password",
                "12121b2b7fdedd5ec5777926650d7119"
        )).isTrue();
        assertThat(verifier.matchesLegacyMd5(
                "wrong",
                "12121b2b7fdedd5ec5777926650d7119"
        )).isFalse();
    }
}
