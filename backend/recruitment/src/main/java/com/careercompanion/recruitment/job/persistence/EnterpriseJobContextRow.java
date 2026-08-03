package com.careercompanion.recruitment.job.persistence;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;

public record EnterpriseJobContextRow(
        long enterpriseId,
        Long linkedCompanyId,
        EnterpriseAccountStatus accountStatus,
        Long companyId,
        CompanyReviewStatus companyReviewStatus
) {
}
