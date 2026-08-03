package com.careercompanion.recruitment.account.application;

import com.careercompanion.framework.auth.PrincipalType;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryViews.ApplicantPrincipal;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryViews.EnterprisePrincipal;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryViews.ResetTicket;
import com.careercompanion.recruitment.account.application.AccountAuxiliaryViews.VerificationDelivery;
import com.careercompanion.recruitment.account.application.ContactNormalizer.ContactType;
import com.careercompanion.recruitment.account.persistence.AccountAuxiliaryMapper;
import com.careercompanion.recruitment.account.persistence.AccountAuxiliaryMapper.ApplicantRow;
import com.careercompanion.recruitment.account.persistence.AccountAuxiliaryMapper.EnterpriseRegistrationRow;
import com.careercompanion.recruitment.account.persistence.AccountAuxiliaryMapper.NewApplicantRow;
import com.careercompanion.recruitment.account.persistence.AccountAuxiliaryMapper.NewCompanyRow;
import com.careercompanion.recruitment.account.persistence.AccountAuxiliaryMapper.NewEnterpriseRow;
import com.careercompanion.recruitment.account.web.AccountRequests;
import com.careercompanion.recruitment.auth.application.CredentialVerifier;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
@Profile("identity")
public class AccountAuxiliaryService {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{4,64}$");

    private final AccountAuxiliaryMapper mapper;
    private final ContactNormalizer contacts;
    private final VerificationService verification;
    private final CredentialVerifier credentials;

    public AccountAuxiliaryService(
            AccountAuxiliaryMapper mapper,
            ContactNormalizer contacts,
            VerificationService verification,
            CredentialVerifier credentials
    ) {
        this.mapper = mapper;
        this.contacts = contacts;
        this.verification = verification;
        this.credentials = credentials;
    }

    @Transactional(readOnly = true)
    public VerificationDelivery sendPublicCode(AccountRequests.VerificationCode request) {
        if (request == null
                || request.purpose() == null
                || request.contactType() == null
                || request.purpose() == VerificationPurpose.USER_PASSWORD_CHANGE) {
            throw AccountAuxiliaryException.validation();
        }
        String normalized = contacts.normalize(request.contactType(), request.target(), false);
        ApplicantRow account = request.purpose() == VerificationPurpose.USER_PASSWORD_RESET
                ? findByContact(request.contactType(), normalized)
                : null;
        if (request.purpose() == VerificationPurpose.USER_PASSWORD_RESET
                && account == null) {
            return verification.sendUnverifiable(
                    request.purpose(),
                    request.contactType(),
                    normalized,
                    contacts.mask(request.contactType(), normalized)
            );
        }
        return verification.send(
                request.purpose(),
                request.contactType(),
                normalized,
                contacts.mask(request.contactType(), normalized),
                account == null ? null : account.id(),
                account == null ? null : account.version()
        );
    }

    @Transactional
    public ApplicantPrincipal registerApplicant(
            AccountRequests.ApplicantRegistration request
    ) {
        if (request == null || request.contactType() == null) {
            throw AccountAuxiliaryException.validation();
        }
        String username = normalizeUsername(request.username());
        String nickname = normalizeText(request.nickname(), 1, 64);
        validatePassword(request.password(), request.confirmPassword());
        String contact = contacts.normalize(request.contactType(), request.target(), false);
        VerificationService.VerificationBinding binding = verification.verify(
                VerificationPurpose.USER_REGISTER,
                contact,
                request.code()
        );
        if (binding.principalId() != null || binding.accountVersion() != null) {
            throw AccountAuxiliaryException.verificationInvalid();
        }
        String phone = request.contactType() == ContactType.PHONE ? contact : null;
        String email = request.contactType() == ContactType.EMAIL ? contact : null;
        NewApplicantRow inserted = new NewApplicantRow(
                username,
                credentials.bcrypt(request.password()),
                nickname,
                phone,
                email
        );
        try {
            mapper.insertApplicant(inserted);
        }
        catch (DuplicateKeyException exception) {
            throw classifyDuplicate(exception);
        }
        ApplicantRow created = mapper.findApplicant(inserted.getId());
        return new ApplicantPrincipal(
                PrincipalType.USER,
                created.id(),
                created.username(),
                created.nickname(),
                created.status(),
                created.version(),
                created.createdAt()
        );
    }

    @Transactional
    public EnterprisePrincipal registerEnterprise(
            AccountRequests.EnterpriseRegistration request
    ) {
        if (request == null) {
            throw AccountAuxiliaryException.validation();
        }
        String username = normalizeUsername(request.username());
        String companyName = normalizeText(request.companyName(), 2, 100);
        validatePassword(request.password(), request.confirmPassword());
        NewCompanyRow company = new NewCompanyRow(companyName);
        NewEnterpriseRow account;
        try {
            mapper.insertCompany(company);
            account = new NewEnterpriseRow(
                    username,
                    credentials.bcrypt(request.password()),
                    company.getId()
            );
            mapper.insertEnterprise(account);
        }
        catch (DuplicateKeyException exception) {
            throw classifyDuplicate(exception);
        }
        EnterpriseRegistrationRow created =
                mapper.findEnterpriseRegistration(account.getId());
        if (created == null) {
            throw new IllegalStateException(
                    "Created enterprise account could not be reloaded"
            );
        }
        return new EnterprisePrincipal(
                PrincipalType.ENTERPRISE,
                created.id(),
                created.username(),
                created.status(),
                created.version(),
                created.companyId(),
                created.companyName(),
                created.reviewStatus(),
                created.createdAt()
        );
    }

    @Transactional(readOnly = true)
    public ResetTicket verifyPasswordReset(
            AccountRequests.PasswordResetVerification request
    ) {
        if (request == null || request.contactType() == null) {
            throw AccountAuxiliaryException.validation();
        }
        String contact = contacts.normalize(request.contactType(), request.target(), false);
        VerificationService.VerificationBinding binding = verification.verify(
                VerificationPurpose.USER_PASSWORD_RESET,
                contact,
                request.code()
        );
        ApplicantRow current = findByContact(request.contactType(), contact);
        if (current == null
                || binding.principalId() == null
                || binding.accountVersion() == null
                || binding.principalId() != current.id()
                || binding.accountVersion() != current.version()) {
            throw AccountAuxiliaryException.verificationInvalid();
        }
        return new ResetTicket(
                verification.issueResetTicket(binding),
                verification.ticketTtlSeconds()
        );
    }

    @Transactional
    public long resetPassword(AccountRequests.PasswordReset request) {
        if (request == null) {
            throw AccountAuxiliaryException.validation();
        }
        validatePassword(request.newPassword(), request.confirmPassword());
        VerificationService.ResetBinding binding =
                verification.consumeResetTicket(request.resetTicket());
        ApplicantRow current = mapper.findApplicantForUpdate(binding.principalId());
        if (current == null || current.version() != binding.accountVersion()) {
            throw AccountAuxiliaryException.resetTicketInvalid();
        }
        if (matches(current, request.newPassword())) {
            throw AccountAuxiliaryException.passwordReuse();
        }
        int updated = mapper.updateApplicantPassword(
                current.id(),
                current.version(),
                credentials.bcrypt(request.newPassword())
        );
        if (updated != 1) {
            throw AccountAuxiliaryException.accountVersionConflict();
        }
        return current.id();
    }

    @Transactional(readOnly = true)
    public VerificationDelivery sendPasswordChangeCode(long applicantId) {
        ApplicantRow current = mapper.findApplicant(applicantId);
        if (current == null) {
            throw AccountAuxiliaryException.accountNotFound();
        }
        ContactType type;
        String normalized;
        if (current.phone() != null && !current.phone().isBlank()) {
            type = ContactType.PHONE;
            normalized = contacts.normalizePhone(current.phone(), false);
        }
        else if (current.email() != null && !current.email().isBlank()) {
            type = ContactType.EMAIL;
            normalized = contacts.normalizeEmail(current.email(), false);
        }
        else {
            throw AccountAuxiliaryException.contactRequired();
        }
        return verification.send(
                VerificationPurpose.USER_PASSWORD_CHANGE,
                type,
                normalized,
                contacts.mask(type, normalized),
                current.id(),
                current.version()
        );
    }

    @Transactional
    public long changePassword(
            long applicantId,
            AccountRequests.PasswordChange request
    ) {
        if (request == null) {
            throw AccountAuxiliaryException.validation();
        }
        validatePassword(request.newPassword(), request.confirmPassword());
        ApplicantRow before = mapper.findApplicant(applicantId);
        if (before == null) {
            throw AccountAuxiliaryException.accountNotFound();
        }
        ContactType type;
        String contact;
        if (before.phone() != null && !before.phone().isBlank()) {
            type = ContactType.PHONE;
            contact = contacts.normalizePhone(before.phone(), false);
        }
        else if (before.email() != null && !before.email().isBlank()) {
            type = ContactType.EMAIL;
            contact = contacts.normalizeEmail(before.email(), false);
        }
        else {
            throw AccountAuxiliaryException.contactRequired();
        }
        VerificationService.VerificationBinding binding = verification.verify(
                VerificationPurpose.USER_PASSWORD_CHANGE,
                contact,
                request.code()
        );
        ApplicantRow current = mapper.findApplicantForUpdate(applicantId);
        if (current == null) {
            throw AccountAuxiliaryException.accountNotFound();
        }
        if (binding.principalId() == null
                || binding.accountVersion() == null
                || binding.principalId() != current.id()
                || binding.accountVersion() != current.version()) {
            throw AccountAuxiliaryException.verificationInvalid();
        }
        if (!matches(current, request.oldPassword())) {
            throw AccountAuxiliaryException.currentPasswordInvalid();
        }
        if (matches(current, request.newPassword())) {
            throw AccountAuxiliaryException.passwordReuse();
        }
        if (mapper.updateApplicantPassword(
                current.id(),
                current.version(),
                credentials.bcrypt(request.newPassword())
        ) != 1) {
            throw AccountAuxiliaryException.accountVersionConflict();
        }
        return current.id();
    }

    private ApplicantRow findByContact(ContactType type, String contact) {
        return mapper.findApplicantByContact(
                type.name(),
                contact,
                type == ContactType.PHONE
                        ? contacts.legacyPhoneCandidate(contact)
                        : contact
        );
    }

    private String normalizeUsername(String value) {
        if (value == null) {
            throw AccountAuxiliaryException.validation();
        }
        String normalized = value.trim();
        if (!USERNAME.matcher(normalized).matches()) {
            throw AccountAuxiliaryException.validation();
        }
        return normalized;
    }

    private String normalizeText(String value, int min, int max) {
        if (value == null) {
            throw AccountAuxiliaryException.validation();
        }
        String normalized = value.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < min || length > max) {
            throw AccountAuxiliaryException.validation();
        }
        return normalized;
    }

    private void validatePassword(String password, String confirmation) {
        if (password == null
                || confirmation == null
                || !password.equals(confirmation)
                || password.length() < 8
                || password.length() > 128
                || password.codePoints().noneMatch(Character::isLetter)
                || password.codePoints().noneMatch(Character::isDigit)
                || password.codePoints().anyMatch(Character::isISOControl)) {
            throw AccountAuxiliaryException.validation();
        }
    }

    private boolean matches(ApplicantRow row, String password) {
        if ("BCRYPT".equals(row.passwordAlgorithm())) {
            return credentials.matchesBcrypt(password, row.passwordHash());
        }
        return "LEGACY_MD5".equals(row.passwordAlgorithm())
                && credentials.matchesLegacyMd5(password, row.passwordHash());
    }

    private AccountAuxiliaryException classifyDuplicate(DuplicateKeyException exception) {
        String message = exception.getMostSpecificCause().getMessage()
                .toLowerCase(Locale.ROOT);
        return message.contains("username")
                ? AccountAuxiliaryException.usernameExists()
                : AccountAuxiliaryException.contactExists();
    }
}
