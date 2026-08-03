package com.careercompanion.recruitment.enterprise.admin.persistence;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;

import java.time.LocalDateTime;

public record AdminEnterpriseReviewSummaryRow(
        long companyId,
        String companyName,
        String logoUrl,
        String industry,
        String city,
        CompanyReviewStatus reviewStatus,
        long profileVersion,
        LocalDateTime submittedAt,
        long accountId,
        String username,
        EnterpriseAccountStatus accountStatus,
        LocalDateTime updatedAt
) {
}
