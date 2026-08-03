package com.careercompanion.recruitment.profile.persistence;

import com.careercompanion.recruitment.profile.domain.EducationLevel;
import com.careercompanion.recruitment.profile.domain.Gender;

import java.time.LocalDateTime;

public record ApplicantProfileRow(
        long applicantId,
        String username,
        String displayName,
        String avatarUrl,
        String phone,
        String email,
        Long profileApplicantId,
        Gender gender,
        String schoolName,
        String majorName,
        EducationLevel educationLevel,
        Integer graduationYear,
        Long profileVersion,
        LocalDateTime profileCreatedAt,
        LocalDateTime profileUpdatedAt
) {

    public boolean profileExists() {
        return profileApplicantId != null;
    }
}
