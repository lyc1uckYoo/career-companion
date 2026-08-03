package com.careercompanion.recruitment.job.application;

import com.careercompanion.recruitment.job.domain.EmploymentType;
import com.careercompanion.recruitment.job.domain.JobLifecycleStatus;

import java.util.Locale;

public record EnterpriseJobQuery(
        int page,
        int size,
        int offset,
        String keyword,
        JobLifecycleStatus status,
        EmploymentType employmentType,
        String city
) {
    public static EnterpriseJobQuery parse(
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
                throw EnterpriseJobException.validationFailed();
            }
            String keyword = escapeLike(normalizeOptional(keywordValue, 100));
            String city = normalizeOptional(cityValue, 50);
            JobLifecycleStatus status = parseEnum(
                    statusValue,
                    JobLifecycleStatus.class
            );
            EmploymentType employmentType = parseEnum(
                    employmentTypeValue,
                    EmploymentType.class
            );
            return new EnterpriseJobQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    keyword,
                    status,
                    employmentType,
                    city
            );
        } catch (EnterpriseJobException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw EnterpriseJobException.validationFailed();
        }
    }

    private static String normalizeOptional(String value, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw EnterpriseJobException.validationFailed();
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
            throw EnterpriseJobException.validationFailed();
        }
    }
}
