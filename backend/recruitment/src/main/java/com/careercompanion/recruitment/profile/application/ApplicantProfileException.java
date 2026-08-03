package com.careercompanion.recruitment.profile.application;

import com.careercompanion.framework.web.ApiException;
import org.springframework.http.HttpStatus;

public final class ApplicantProfileException extends ApiException {

    private ApplicantProfileException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }

    public static ApplicantProfileException versionConflict() {
        return new ApplicantProfileException(
                "PROFILE_VERSION_CONFLICT",
                "Applicant profile was changed by another request"
        );
    }

    public static ApplicantProfileException phoneConflict() {
        return new ApplicantProfileException(
                "PROFILE_PHONE_CONFLICT",
                "Phone number is already in use"
        );
    }

    public static ApplicantProfileException emailConflict() {
        return new ApplicantProfileException(
                "PROFILE_EMAIL_CONFLICT",
                "Email address is already in use"
        );
    }
}
