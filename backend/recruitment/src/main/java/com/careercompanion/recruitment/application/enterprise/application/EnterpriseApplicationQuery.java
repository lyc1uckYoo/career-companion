package com.careercompanion.recruitment.application.enterprise.application;

import com.careercompanion.recruitment.application.domain.ApplicationStatus;

import java.util.Locale;

public record EnterpriseApplicationQuery(
        int page,
        int size,
        int offset,
        ApplicationStatus status,
        Long jobId,
        String keyword
) {

    public static EnterpriseApplicationQuery parse(
            String pageValue,
            String sizeValue,
            String statusValue,
            String jobIdValue,
            String keywordValue
    ) {
        try {
            int page = Integer.parseInt(pageValue);
            int size = Integer.parseInt(sizeValue);
            if (page < 1 || size < 1 || size > 100) {
                throw EnterpriseApplicationException.validationFailed();
            }
            return new EnterpriseApplicationQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    parseStatus(statusValue),
                    parseJobId(jobIdValue),
                    escapeLike(normalizeKeyword(keywordValue))
            );
        } catch (EnterpriseApplicationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw EnterpriseApplicationException.validationFailed();
        }
    }

    private static ApplicationStatus parseStatus(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return ApplicationStatus.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw EnterpriseApplicationException.validationFailed();
        }
    }

    private static Long parseJobId(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        long jobId = Long.parseLong(value.trim());
        if (jobId <= 0) {
            throw EnterpriseApplicationException.validationFailed();
        }
        return jobId;
    }

    private static String normalizeKeyword(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > 100) {
            throw EnterpriseApplicationException.validationFailed();
        }
        return normalized;
    }

    private static String escapeLike(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("=", "==")
                .replace("%", "=%")
                .replace("_", "=_");
    }
}
