package com.careercompanion.recruitment.account.application;

import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.account.application.ContactNormalizer.ContactType;

import java.time.Instant;

public final class AccountAuxiliaryViews {

    private AccountAuxiliaryViews() {
    }

    public record VerificationDelivery(
            ContactType contactType,
            String maskedTarget,
            int expiresInSeconds,
            int retryAfterSeconds,
            String localCode
    ) {
    }

    public record ResetTicket(
            String resetTicket,
            int expiresInSeconds
    ) {
    }

    public record ApplicantPrincipal(
            PrincipalType principalType,
            long principalId,
            String username,
            String displayName,
            String status,
            int version,
            Instant createdAt
    ) {
    }

    public record EnterprisePrincipal(
            PrincipalType principalType,
            long principalId,
            String username,
            String status,
            int version,
            long companyId,
            String companyName,
            String companyReviewStatus,
            Instant createdAt
    ) {
    }
}
