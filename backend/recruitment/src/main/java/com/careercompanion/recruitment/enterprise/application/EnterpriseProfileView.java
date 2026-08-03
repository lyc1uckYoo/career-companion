package com.careercompanion.recruitment.enterprise.application;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;

import java.time.LocalDateTime;

public record EnterpriseProfileView(
        long companyId,
        String name,
        String logoUrl,
        String industry,
        String city,
        String address,
        String websiteUrl,
        String recruitmentUrl,
        Integer scaleCode,
        String description,
        CompanyReviewStatus reviewStatus,
        long version,
        LocalDateTime submittedAt,
        String lastReviewReason,
        LocalDateTime lastReviewedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
