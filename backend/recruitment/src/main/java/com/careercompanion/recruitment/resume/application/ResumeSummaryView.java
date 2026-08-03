package com.careercompanion.recruitment.resume.application;

import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;

import java.time.LocalDateTime;

public record ResumeSummaryView(
        long id,
        String title,
        String description,
        ResumeStatus status,
        boolean defaultResume,
        ResumeTemplateCode templateCode,
        String name,
        String phone,
        String email,
        String targetPosition,
        String avatarUrl,
        int completeness,
        long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
