package com.careercompanion.recruitment.job.admin.application;

import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.util.Locale;

public record AdminJobReviewQuery(
        int page,
        int size,
        int offset,
        String keyword,
        JobLifecycleStatus status,
        EmploymentType employmentType,
        String city
) {
    public static AdminJobReviewQuery parse(
            String pageValue,
            String sizeValue,
            String keywordValue,
            String statusValue,
            String employmentTypeValue,
            String cityValue
    ) {
        try {
            int page = Integer.parseInt(pageValue);
            int size = Integer.parseInt(sizeValue);
            if (page < 1 || size < 1 || size > 100) {
                throw AdminJobReviewException.validationFailed();
            }
            String keyword = escapeLike(normalizeOptional(keywordValue, 100));
            String city = normalizeOptional(cityValue, 50);
            JobLifecycleStatus status = statusValue == null
                    ? JobLifecycleStatus.PENDING_REVIEW
                    : parseEnum(statusValue, JobLifecycleStatus.class);
            return new AdminJobReviewQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    keyword,
                    status,
                    parseEnum(employmentTypeValue, EmploymentType.class),
                    city
            );
        } catch (AdminJobReviewException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw AdminJobReviewException.validationFailed();
        }
    }

    public boolean pendingReviewOrder() {
        return status == JobLifecycleStatus.PENDING_REVIEW;
    }

    private static String normalizeOptional(String value, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw AdminJobReviewException.validationFailed();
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

    private static <E extends Enum<E>> E parseEnum(
            String value,
            Class<E> enumType
    ) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Enum.valueOf(
                    enumType,
                    value.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw AdminJobReviewException.validationFailed();
        }
    }
}
