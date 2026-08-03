package com.careercompanion.recruitment.profile.application;

import com.careercompanion.recruitment.profile.domain.EducationLevel;
import com.careercompanion.recruitment.profile.domain.Gender;

import java.time.LocalDateTime;

public record ApplicantProfileView(
        long principalId,
        String username,
        String displayName,
        String avatarUrl,
        String phone,
        String email,
        Gender gender,
        String schoolName,
        String majorName,
        EducationLevel educationLevel,
        Integer graduationYear,
        long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
