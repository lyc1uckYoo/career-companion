package com.careercompanion.recruitment.application.application;

import com.careercompanion.recruitment.application.domain.ApplicationStatus;

import java.util.Locale;

public record ApplicantApplicationQuery(
        int page,
        int size,
        int offset,
        ApplicationStatus status,
        String keyword
) {

    public static ApplicantApplicationQuery parse(
            String pageValue,
            String sizeValue,
            String statusValue,
            String keywordValue
    ) {
        try {
            int page = Integer.parseInt(pageValue);
            int size = Integer.parseInt(sizeValue);
            if (page < 1 || size < 1 || size > 100) {
                throw ApplicantApplicationException.validationFailed();
            }
            ApplicationStatus status = parseStatus(statusValue);
            String keyword = normalizeKeyword(keywordValue);
            return new ApplicantApplicationQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    status,
                    escapeLike(keyword)
            );
        } catch (ApplicantApplicationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw ApplicantApplicationException.validationFailed();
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
            throw ApplicantApplicationException.validationFailed();
        }
    }

    private static String normalizeKeyword(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > 100) {
            throw ApplicantApplicationException.validationFailed();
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
