package com.careercompanion.recruitment.interview.application;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

public final class InterviewTimeCodec {

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private InterviewTimeCodec() {
    }

    public static Instant parseRequired(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw InterviewException.validationFailed();
        }
        try {
            return OffsetDateTime.parse(value.trim())
                    .toInstant()
                    .truncatedTo(ChronoUnit.MILLIS);
        } catch (DateTimeParseException exception) {
            throw InterviewException.validationFailed();
        }
    }

    static Instant parseOptional(String value) {
        return value == null || value.trim().isEmpty()
                ? null
                : parseRequired(value);
    }

    public static String format(Instant value) {
        return value == null
                ? null
                : FORMATTER.format(value.atZone(DISPLAY_ZONE));
    }

    public static Instant truncate(Instant value) {
        return value.truncatedTo(ChronoUnit.MILLIS);
    }
}
