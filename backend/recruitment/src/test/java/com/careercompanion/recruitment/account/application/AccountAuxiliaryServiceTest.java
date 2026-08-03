package com.careercompanion.recruitment.account.application;

import com.careercompanion.recruitment.account.application.AccountAuxiliaryViews.VerificationDelivery;
import com.careercompanion.recruitment.account.application.ContactNormalizer.ContactType;
import com.careercompanion.recruitment.account.persistence.AccountAuxiliaryMapper;
import com.careercompanion.recruitment.account.web.AccountRequests;
import com.careercompanion.recruitment.auth.application.CredentialVerifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountAuxiliaryServiceTest {

    private AccountAuxiliaryMapper mapper;
    private VerificationService verification;
    private AccountAuxiliaryService service;

    @BeforeEach
    void setUp() {
        mapper = mock(AccountAuxiliaryMapper.class);
        verification = mock(VerificationService.class);
        service = new AccountAuxiliaryService(
                mapper,
                new ContactNormalizer(),
                verification,
                mock(CredentialVerifier.class)
        );
    }

    @Test
    void nonexistentPasswordResetUsesOnlyAnUnverifiableDelivery() {
        VerificationDelivery delivery = new VerificationDelivery(
                ContactType.PHONE,
                "+*********3699",
                300,
                60,
                "123456"
        );
        when(verification.sendUnverifiable(
                VerificationPurpose.USER_PASSWORD_RESET,
                ContactType.PHONE,
                "+8613900003699",
                "+*********3699"
        )).thenReturn(delivery);

        VerificationDelivery actual = service.sendPublicCode(
                new AccountRequests.VerificationCode(
                        VerificationPurpose.USER_PASSWORD_RESET,
                        ContactType.PHONE,
                        "13900003699"
                )
        );

        assertThat(actual).isEqualTo(delivery);
        verify(verification).sendUnverifiable(
                VerificationPurpose.USER_PASSWORD_RESET,
                ContactType.PHONE,
                "+8613900003699",
                "+*********3699"
        );
        verify(verification, never()).send(
                any(), any(), anyString(), anyString(), any(), any()
        );
    }
}
