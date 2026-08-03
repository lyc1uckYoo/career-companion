package com.careercompanion.recruitment.enterprise.admin.persistence;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;

import java.time.LocalDateTime;

public record AdminEnterpriseReviewDetailRow(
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
        Long accountId,
        String username,
        EnterpriseAccountStatus accountStatus
) {

    public boolean hasAccount() {
        return accountId != null
                && username != null
                && accountStatus != null;
    }
}
