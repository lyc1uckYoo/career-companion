package com.careercompanion.recruitment.enterprise.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewRuleException;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewStateMachine;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseReviewTransition;
import com.careercompanion.recruitment.enterprise.persistence.EnterpriseProfileMapper;
import com.careercompanion.recruitment.enterprise.persistence.EnterpriseProfileRow;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
@Profile("identity")
public class EnterpriseProfileService {

    private static final Pattern CONTROLLED_LOGO =
            Pattern.compile("^/api/files/(?!.*\\.\\.)[A-Za-z0-9._/-]+$");

    private final EnterpriseProfileMapper mapper;

    public EnterpriseProfileService(EnterpriseProfileMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public EnterpriseProfileView get(long enterpriseId) {
        return toView(requireCompany(mapper.findByEnterpriseId(enterpriseId)));
    }

    @Transactional
    public EnterpriseProfileView update(
            long enterpriseId,
            EnterpriseProfileCommand command
    ) {
        EnterpriseProfileRow current = requireCompany(
                mapper.findByEnterpriseIdForUpdate(enterpriseId)
        );
        requireEnabled(current);
        requireEditable(current.reviewStatus());
        validateCommand(command, current.logoUrl());
        if (current.profileVersion() == null
                || current.profileVersion() != command.version()) {
            throw EnterpriseProfileException.profileVersionConflict();
        }
        if (sameProfile(current, command)) {
            return toView(current);
        }

        EnterpriseReviewTransition transition = translateRules(() ->
                EnterpriseReviewStateMachine.profileChanged(
                        current.reviewStatus(),
                        current.accountStatus()
                )
        );
        int updated = mapper.updateCompanyProfile(
                current.companyId(),
                command.version(),
                current.reviewStatus(),
                transition.companyStatus(),
                command
        );
        if (updated != 1) {
            throw translateProfileRace(enterpriseId, command.version());
        }
        updateAccountStatusIfRequired(current, transition);
        return toView(requireCompany(mapper.findByEnterpriseId(enterpriseId)));
    }

    @Transactional
    public EnterpriseProfileView submit(long enterpriseId, long expectedVersion) {
        if (expectedVersion < 0) {
            throw EnterpriseProfileException.validationFailed();
        }
        EnterpriseProfileRow current = requireCompany(
                mapper.findByEnterpriseIdForUpdate(enterpriseId)
        );
        requireEnabled(current);
        if (current.profileVersion() == null
                || current.profileVersion() != expectedVersion) {
            throw EnterpriseProfileException.reviewVersionConflict();
        }
        requireSubmissionState(current.reviewStatus());
        if (!isComplete(current)) {
            throw EnterpriseProfileException.profileIncomplete();
        }

        EnterpriseReviewTransition transition = translateRules(() ->
                EnterpriseReviewStateMachine.submit(
                        current.reviewStatus(),
                        current.accountStatus(),
                        current.profileVersion(),
                        current.lastReviewedProfileVersion()
                )
        );
        if (mapper.submitReview(
                current.companyId(),
                expectedVersion,
                current.reviewStatus()
        ) != 1) {
            throw translateSubmissionRace(enterpriseId, expectedVersion);
        }
        if (transition.accountStatus() != current.accountStatus()) {
            throw EnterpriseProfileException.reviewStateConflict();
        }
        return toView(requireCompany(mapper.findByEnterpriseId(enterpriseId)));
    }

    private void updateAccountStatusIfRequired(
            EnterpriseProfileRow current,
            EnterpriseReviewTransition transition
    ) {
        if (transition.accountStatus() == current.accountStatus()) {
            return;
        }
        if (mapper.updateAccountStatus(
                current.enterpriseId(),
                current.companyId(),
                current.accountStatus(),
                transition.accountStatus()
        ) != 1) {
            throw EnterpriseProfileException.reviewStateConflict();
        }
    }

    private EnterpriseProfileRow requireCompany(EnterpriseProfileRow row) {
        if (row == null) {
            throw AuthorizationException.forbidden();
        }
        if (!row.hasValidCompanyLink()) {
            throw EnterpriseProfileException.companyLinkMissing();
        }
        return row;
    }

    private void requireEnabled(EnterpriseProfileRow row) {
        if (row.accountStatus() == EnterpriseAccountStatus.DISABLED) {
            throw EnterpriseProfileException.accountDisabled();
        }
    }

    private void requireSubmissionState(CompanyReviewStatus status) {
        if (status == CompanyReviewStatus.PENDING_REVIEW) {
            throw EnterpriseProfileException.reviewInProgress();
        }
        if (status != CompanyReviewStatus.DRAFT
                && status != CompanyReviewStatus.REJECTED) {
            throw EnterpriseProfileException.reviewStateConflict();
        }
    }

    private void requireEditable(CompanyReviewStatus status) {
        if (status == CompanyReviewStatus.PENDING_REVIEW) {
            throw EnterpriseProfileException.reviewInProgress();
        }
    }

    private void validateCommand(EnterpriseProfileCommand command, String currentLogoUrl) {
        if (command == null
                || command.version() < 0
                || !lengthBetween(command.name(), 2, 100)
                || !nullableLength(command.industry(), 100)
                || !nullableLength(command.city(), 50)
                || !nullableLength(command.address(), 255)
                || !nullableLength(command.description(), 2000)
                || !validScale(command.scaleCode())
                || !validHttpUrl(command.websiteUrl(), 512)
                || !validHttpUrl(command.recruitmentUrl(), 512)
                || !validLogo(command.logoUrl(), currentLogoUrl)) {
            throw EnterpriseProfileException.validationFailed();
        }
    }

    private boolean validLogo(String candidate, String currentLogoUrl) {
        if (candidate == null) {
            return true;
        }
        if (candidate.length() > 512) {
            return false;
        }
        if (CONTROLLED_LOGO.matcher(candidate).matches()) {
            return true;
        }
        return candidate.equals(currentLogoUrl) && candidate.startsWith("https://");
    }

    private boolean validHttpUrl(String value, int maxLength) {
        if (value == null) {
            return true;
        }
        if (value.length() > maxLength) {
            return false;
        }
        try {
            URI uri = new URI(value);
            return uri.isAbsolute()
                    && ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null
                    && !uri.getHost().isBlank();
        } catch (URISyntaxException exception) {
            return false;
        }
    }

    private boolean validScale(Integer scaleCode) {
        return scaleCode == null || (scaleCode >= 1 && scaleCode <= 5);
    }

    private boolean nullableLength(String value, int maxLength) {
        return value == null || lengthBetween(value, 1, maxLength);
    }

    private boolean lengthBetween(String value, int minLength, int maxLength) {
        return value != null
                && value.length() >= minLength
                && value.length() <= maxLength;
    }

    private boolean sameProfile(
            EnterpriseProfileRow current,
            EnterpriseProfileCommand command
    ) {
        return Objects.equals(current.name(), command.name())
                && Objects.equals(current.logoUrl(), command.logoUrl())
                && Objects.equals(current.industry(), command.industry())
                && Objects.equals(current.city(), command.city())
                && Objects.equals(current.address(), command.address())
                && Objects.equals(current.websiteUrl(), command.websiteUrl())
                && Objects.equals(current.recruitmentUrl(), command.recruitmentUrl())
                && Objects.equals(current.scaleCode(), command.scaleCode())
                && Objects.equals(current.description(), command.description());
    }

    private boolean isComplete(EnterpriseProfileRow row) {
        return lengthBetween(row.name(), 2, 100)
                && nullableLength(row.industry(), 100)
                && row.industry() != null
                && nullableLength(row.city(), 50)
                && row.city() != null
                && validScale(row.scaleCode())
                && row.scaleCode() != null;
    }

    private EnterpriseProfileException translateProfileRace(
            long enterpriseId,
            long expectedVersion
    ) {
        EnterpriseProfileRow latest = mapper.findByEnterpriseId(enterpriseId);
        if (latest != null
                && latest.hasValidCompanyLink()
                && latest.reviewStatus() == CompanyReviewStatus.PENDING_REVIEW) {
            return EnterpriseProfileException.reviewInProgress();
        }
        if (latest == null
                || latest.profileVersion() == null
                || latest.profileVersion() != expectedVersion) {
            return EnterpriseProfileException.profileVersionConflict();
        }
        return EnterpriseProfileException.reviewStateConflict();
    }

    private EnterpriseProfileException translateSubmissionRace(
            long enterpriseId,
            long expectedVersion
    ) {
        EnterpriseProfileRow latest = mapper.findByEnterpriseId(enterpriseId);
        if (latest != null
                && latest.hasValidCompanyLink()
                && latest.reviewStatus() == CompanyReviewStatus.PENDING_REVIEW) {
            return EnterpriseProfileException.reviewInProgress();
        }
        if (latest == null
                || latest.profileVersion() == null
                || latest.profileVersion() != expectedVersion) {
            return EnterpriseProfileException.reviewVersionConflict();
        }
        return EnterpriseProfileException.reviewStateConflict();
    }

    private EnterpriseReviewTransition translateRules(ReviewRule rule) {
        try {
            return rule.apply();
        } catch (EnterpriseReviewRuleException exception) {
            throw switch (exception.violation()) {
                case ACCOUNT_DISABLED -> EnterpriseProfileException.accountDisabled();
                case REVIEW_IN_PROGRESS -> EnterpriseProfileException.reviewInProgress();
                case PROFILE_CHANGE_REQUIRED ->
                        EnterpriseProfileException.reviewChangeRequired();
                case PROFILE_VERSION_INVALID ->
                        EnterpriseProfileException.reviewVersionConflict();
                case ACCOUNT_STATE_CONFLICT, REVIEW_STATE_CONFLICT, DECISION_REQUIRED ->
                        EnterpriseProfileException.reviewStateConflict();
            };
        }
    }

    private EnterpriseProfileView toView(EnterpriseProfileRow row) {
        return new EnterpriseProfileView(
                row.companyId(),
                row.name(),
                row.logoUrl(),
                row.industry(),
                row.city(),
                row.address(),
                row.websiteUrl(),
                row.recruitmentUrl(),
                row.scaleCode(),
                row.description(),
                row.reviewStatus(),
                row.profileVersion(),
                row.submittedAt(),
                row.lastReviewReason(),
                row.lastReviewedAt(),
                row.createdAt(),
                row.updatedAt()
        );
    }

    @FunctionalInterface
    private interface ReviewRule {
        EnterpriseReviewTransition apply();
    }
}
