package com.careercompanion.recruitment.enterprise.admin.application;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;

import java.time.LocalDateTime;
import java.util.List;

public record AdminEnterpriseReviewDetailView(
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
        long profileVersion,
        LocalDateTime submittedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        long accountId,
        String username,
        EnterpriseAccountStatus accountStatus,
        List<AdminEnterpriseReviewHistoryView> reviewHistory
) {

    public AdminEnterpriseReviewDetailView {
        reviewHistory = List.copyOf(reviewHistory);
    }
}
