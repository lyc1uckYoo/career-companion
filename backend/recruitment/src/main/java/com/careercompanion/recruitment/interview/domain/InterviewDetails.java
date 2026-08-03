package com.careercompanion.recruitment.interview.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import static com.careercompanion.recruitment.interview.domain.InterviewViolation.DETAILS_INVALID;

public record InterviewDetails(
        Instant scheduledStartAt,
        int durationMinutes,
        InterviewMethod method,
        String locationDetails,
        String enterpriseNote
) {

    public InterviewDetails {
        scheduledStartAt = truncate(Objects.requireNonNull(
                scheduledStartAt,
                "scheduledStartAt"
        ));
        Objects.requireNonNull(method, "method");
        locationDetails = normalizeRequired(locationDetails, 1, 512);
        enterpriseNote = normalizeOptional(enterpriseNote, 1, 500);
        if (durationMinutes < 15 || durationMinutes > 480) {
            throw new InterviewRuleException(DETAILS_INVALID);
        }
    }

    static Instant truncate(Instant value) {
        return value.truncatedTo(ChronoUnit.MILLIS);
    }

    private static String normalizeRequired(
            String value,
            int minimum,
            int maximum
    ) {
        if (value == null) {
            throw new InterviewRuleException(DETAILS_INVALID);
        }
        String normalized = value.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < minimum || length > maximum) {
            throw new InterviewRuleException(DETAILS_INVALID);
        }
        return normalized;
    }

    private static String normalizeOptional(
            String value,
            int minimum,
            int maximum
    ) {
        if (value == null) {
            return null;
        }
        return normalizeRequired(value, minimum, maximum);
    }
}
