package com.careercompanion.recruitment.enterprise.admin.application;

import com.careercompanion.recruitment.enterprise.domain.CompanyReviewStatus;
import com.careercompanion.recruitment.enterprise.domain.EnterpriseAccountStatus;

public record AdminEnterpriseReviewQuery(
        int page,
        int size,
        String keyword,
        CompanyReviewStatus reviewStatus,
        EnterpriseAccountStatus accountStatus
) {

    public static AdminEnterpriseReviewQuery parse(
            String page,
            String size,
            String keyword,
            String reviewStatus,
            String accountStatus
    ) {
        int parsedPage = parsePositive(page);
        int parsedSize = parsePositive(size);
        String normalizedKeyword = normalize(keyword);
        if (parsedSize > 100
                || (normalizedKeyword != null && normalizedKeyword.length() > 100)) {
            throw AdminEnterpriseReviewException.validationFailed();
        }
        return new AdminEnterpriseReviewQuery(
                parsedPage,
                parsedSize,
                normalizedKeyword,
                parseReviewStatus(reviewStatus),
                parseAccountStatus(accountStatus)
        );
    }

    public long offset() {
        return (long) (page - 1) * size;
    }

    private static int parsePositive(String value) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 1) {
                throw AdminEnterpriseReviewException.validationFailed();
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw AdminEnterpriseReviewException.validationFailed();
        }
    }

    private static CompanyReviewStatus parseReviewStatus(String value) {
        String normalized = normalize(value);
        if (normalized == null) {
            return null;
        }
        try {
            return CompanyReviewStatus.valueOf(normalized);
        } catch (IllegalArgumentException exception) {
            throw AdminEnterpriseReviewException.validationFailed();
        }
    }

    private static EnterpriseAccountStatus parseAccountStatus(String value) {
        String normalized = normalize(value);
        if (normalized == null) {
            return null;
        }
        try {
            return EnterpriseAccountStatus.valueOf(normalized);
        } catch (IllegalArgumentException exception) {
            throw AdminEnterpriseReviewException.validationFailed();
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
