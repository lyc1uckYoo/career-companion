package com.careercompanion.recruitment.profile.application;

import com.careercompanion.recruitment.profile.domain.EducationLevel;
import com.careercompanion.recruitment.profile.domain.Gender;

import java.util.Locale;

public record ApplicantProfileCommand(
        String displayName,
        String avatarUrl,
        String phone,
        String email,
        Gender gender,
        String schoolName,
        String majorName,
        EducationLevel educationLevel,
        Integer graduationYear,
        long version
) {

    public ApplicantProfileCommand {
        displayName = displayName.trim();
        avatarUrl = nullableTrim(avatarUrl);
        phone = nullableTrim(phone);
        email = nullableTrim(email);
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
        }
        gender = gender == null ? Gender.UNSPECIFIED : gender;
        schoolName = nullableTrim(schoolName);
        majorName = nullableTrim(majorName);
    }

    private static String nullableTrim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
