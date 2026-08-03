package com.careercompanion.recruitment.profile.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.recruitment.profile.domain.Gender;
import com.careercompanion.recruitment.profile.persistence.ApplicantProfileMapper;
import com.careercompanion.recruitment.profile.persistence.ApplicantProfileRow;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Profile("identity")
public class ApplicantProfileService {

    private static final String PHONE_CONSTRAINT = "uk_applicant_phone";
    private static final String EMAIL_CONSTRAINT = "uk_applicant_email";

    private final ApplicantProfileMapper mapper;

    public ApplicantProfileService(ApplicantProfileMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public ApplicantProfileView get(long applicantId) {
        return toView(requireAccount(applicantId));
    }

    @Transactional
    public ApplicantProfileView update(long applicantId, ApplicantProfileCommand command) {
        ApplicantProfileRow current = requireAccount(applicantId);
        if (current.profileExists()) {
            updateExisting(applicantId, current, command);
        } else {
            createFirstProfile(applicantId, command);
        }
        return toView(requireAccount(applicantId));
    }

    private void createFirstProfile(long applicantId, ApplicantProfileCommand command) {
        if (command.version() != 0) {
            throw ApplicantProfileException.versionConflict();
        }
        updateAccount(applicantId, command);
        try {
            mapper.insertProfile(
                    applicantId,
                    command.gender(),
                    command.schoolName(),
                    command.majorName(),
                    command.educationLevel(),
                    command.graduationYear()
            );
        } catch (DuplicateKeyException exception) {
            throw ApplicantProfileException.versionConflict();
        }
    }

    private void updateExisting(
            long applicantId,
            ApplicantProfileRow current,
            ApplicantProfileCommand command
    ) {
        if (current.profileVersion() == null
                || current.profileVersion() != command.version()) {
            throw ApplicantProfileException.versionConflict();
        }
        updateAccount(applicantId, command);
        int updated = mapper.updateProfile(
                applicantId,
                command.version(),
                command.gender(),
                command.schoolName(),
                command.majorName(),
                command.educationLevel(),
                command.graduationYear()
        );
        if (updated != 1) {
            throw ApplicantProfileException.versionConflict();
        }
    }

    private void updateAccount(long applicantId, ApplicantProfileCommand command) {
        try {
            int updated = mapper.updateAccountFields(
                    applicantId,
                    command.displayName(),
                    command.avatarUrl(),
                    command.phone(),
                    command.email()
            );
            if (updated != 1) {
                throw AuthorizationException.forbidden();
            }
        } catch (DuplicateKeyException exception) {
            throw translateDuplicateKey(exception);
        }
    }

    private RuntimeException translateDuplicateKey(DuplicateKeyException exception) {
        String causeText = completeCauseText(exception).toLowerCase(Locale.ROOT);
        if (causeText.contains(PHONE_CONSTRAINT)) {
            return ApplicantProfileException.phoneConflict();
        }
        if (causeText.contains(EMAIL_CONSTRAINT)) {
            return ApplicantProfileException.emailConflict();
        }
        return exception;
    }

    private String completeCauseText(Throwable throwable) {
        StringBuilder result = new StringBuilder();
        Throwable current = throwable;
        while (current != null) {
            if (current.getMessage() != null) {
                result.append(' ').append(current.getMessage());
            }
            current = current.getCause();
        }
        return result.toString();
    }

    private ApplicantProfileRow requireAccount(long applicantId) {
        ApplicantProfileRow row = mapper.findByApplicantId(applicantId);
        if (row == null) {
            throw AuthorizationException.forbidden();
        }
        return row;
    }

    private ApplicantProfileView toView(ApplicantProfileRow row) {
        boolean exists = row.profileExists();
        return new ApplicantProfileView(
                row.applicantId(),
                row.username(),
                row.displayName(),
                row.avatarUrl(),
                row.phone(),
                row.email(),
                exists && row.gender() != null ? row.gender() : Gender.UNSPECIFIED,
                exists ? row.schoolName() : null,
                exists ? row.majorName() : null,
                exists ? row.educationLevel() : null,
                exists ? row.graduationYear() : null,
                exists && row.profileVersion() != null ? row.profileVersion() : 0,
                exists ? row.profileCreatedAt() : null,
                exists ? row.profileUpdatedAt() : null
        );
    }
}
