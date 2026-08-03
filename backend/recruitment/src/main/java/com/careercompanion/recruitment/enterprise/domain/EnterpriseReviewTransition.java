package com.careercompanion.recruitment.enterprise.domain;

public record EnterpriseReviewTransition(
        CompanyReviewStatus companyStatus,
        EnterpriseAccountStatus accountStatus
) {
}
