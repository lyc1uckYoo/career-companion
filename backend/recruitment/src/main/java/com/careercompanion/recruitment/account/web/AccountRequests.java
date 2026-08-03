package com.careercompanion.recruitment.account.web;

import com.careercompanion.recruitment.account.application.AccountAuxiliaryException;
import com.careercompanion.recruitment.account.application.ContactNormalizer.ContactType;
import com.careercompanion.recruitment.account.application.VerificationPurpose;
import com.fasterxml.jackson.annotation.JsonAnySetter;

public final class AccountRequests {

    private AccountRequests() {
    }

    public record VerificationCode(
            VerificationPurpose purpose,
            ContactType contactType,
            String target
    ) {
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }
    }

    public record ApplicantRegistration(
            String username,
            String password,
            String confirmPassword,
            String nickname,
            ContactType contactType,
            String target,
            String code
    ) {
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }
    }

    public record EnterpriseRegistration(
            String username,
            String password,
            String confirmPassword,
            String companyName
    ) {
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }
    }

    public record PasswordResetVerification(
            ContactType contactType,
            String target,
            String code
    ) {
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }
    }

    public record PasswordReset(
            String resetTicket,
            String newPassword,
            String confirmPassword
    ) {
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }
    }

    public record PasswordChange(
            String oldPassword,
            String newPassword,
            String confirmPassword,
            String code
    ) {
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw AccountAuxiliaryException.validation();
        }
    }
}
