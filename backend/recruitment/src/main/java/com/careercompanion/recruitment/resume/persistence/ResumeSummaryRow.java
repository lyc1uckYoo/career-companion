package com.careercompanion.recruitment.resume.persistence;

import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;

import java.time.LocalDateTime;

public record ResumeSummaryRow(
        long id,
        long applicantId,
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
