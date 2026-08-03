package com.careercompanion.recruitment.interview.application;

import com.careercompanion.recruitment.interview.domain.InterviewStatus;

import java.time.Instant;
import java.util.Locale;

public record ApplicantInterviewQuery(
        int page,
        int size,
        int offset,
        InterviewStatus status,
        Instant dateFrom,
        Instant dateTo
) {

    public static ApplicantInterviewQuery parse(
            String pageValue,
            String sizeValue,
            String statusValue,
            String dateFromValue,
            String dateToValue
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
            return new ApplicantInterviewQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    parseStatus(statusValue),
                    dateFrom,
                    dateTo
            );
        } catch (InterviewException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw InterviewException.validationFailed();
        }
    }

    private static InterviewStatus parseStatus(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return InterviewStatus.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw InterviewException.validationFailed();
        }
    }
}
