package com.careercompanion.recruitment.enterprise.persistence;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;

import java.time.LocalDateTime;

public record EnterpriseProfileRow(
        long enterpriseId,
        Long linkedCompanyId,
        EnterpriseAccountStatus accountStatus,
        Long companyId,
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
        Long profileVersion,
        LocalDateTime submittedAt,
        Long lastReviewedProfileVersion,
        String lastReviewReason,
        LocalDateTime lastReviewedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public boolean hasValidCompanyLink() {
        return linkedCompanyId != null
                && companyId != null
                && linkedCompanyId.equals(companyId);
    }
}
