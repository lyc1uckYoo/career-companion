package com.careercompanion.recruitment.interview.application;

import com.careercompanion.recruitment.interview.domain.InterviewMethod;
import com.careercompanion.recruitment.interview.domain.InterviewStatus;

import java.time.Instant;
import java.util.Locale;

public record EnterpriseInterviewQuery(
        int page,
        int size,
        int offset,
        InterviewStatus status,
        InterviewMethod method,
        Long jobId,
        String keyword,
        Instant dateFrom,
        Instant dateTo,
        Sort sort
) {

    public enum Sort {
        TIME_ASC,
        TIME_DESC
    }

    public static EnterpriseInterviewQuery parse(
            String pageValue,
            String sizeValue,
            String statusValue,
            String methodValue,
            String jobIdValue,
            String keywordValue,
            String dateFromValue,
            String dateToValue,
            String sortValue
    ) {
        try {
            int page = Integer.parseInt(pageValue);
            int size = Integer.parseInt(sizeValue);
            if (page < 1 || size < 1 || size > 100) {
                throw InterviewException.validationFailed();
            }
            Instant dateFrom = InterviewTimeCodec.parseOptional(
                    dateFromValue
            );
            Instant dateTo = InterviewTimeCodec.parseOptional(dateToValue);
            if (dateFrom != null
                    && dateTo != null
                    && !dateFrom.isBefore(dateTo)) {
                throw InterviewException.validationFailed();
            }
            return new EnterpriseInterviewQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    parseEnum(statusValue, InterviewStatus.class),
                    parseEnum(methodValue, InterviewMethod.class),
                    parseJobId(jobIdValue),
                    escapeLike(normalizeKeyword(keywordValue)),
                    dateFrom,
                    dateTo,
                    parseSort(sortValue)
            );
        } catch (InterviewException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw InterviewException.validationFailed();
        }
    }

    private static Long parseJobId(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        long parsed = Long.parseLong(value.trim());
        if (parsed <= 0) {
            throw InterviewException.validationFailed();
        }
        return parsed;
    }

    private static String normalizeKeyword(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.codePointCount(0, normalized.length()) > 100) {
            throw InterviewException.validationFailed();
        }
        return normalized;
    }

    private static String escapeLike(String value) {
        return value == null
                ? null
                : value.replace("=", "==")
                        .replace("%", "=%")
                        .replace("_", "=_");
    }

    private static Sort parseSort(String value) {
        return value == null || value.trim().isEmpty()
                ? Sort.TIME_ASC
                : parseEnum(value, Sort.class);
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
            throw InterviewException.validationFailed();
        }
    }
}
