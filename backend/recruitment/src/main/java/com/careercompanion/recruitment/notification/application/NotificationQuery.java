package com.careercompanion.recruitment.notification.application;

import com.careercompanion.recruitment.notification.domain.NotificationCategory;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public record NotificationQuery(
        int page,
        int size,
        int offset,
        ReadStatus readStatus,
        NotificationCategory category,
        Instant dateFrom,
        Instant dateTo
) {

    public enum ReadStatus {
        READ,
        UNREAD
    }

    public static NotificationQuery parse(
            String pageValue,
            String sizeValue,
            String readStatusValue,
            String categoryValue,
            String dateFromValue,
            String dateToValue
    ) {
        try {
            int page = Integer.parseInt(pageValue);
            int size = Integer.parseInt(sizeValue);
            if (page < 1 || size < 1 || size > 100) {
                throw NotificationException.validationFailed();
            }
            Instant dateFrom = parseInstant(dateFromValue);
            Instant dateTo = parseInstant(dateToValue);
            if (dateFrom != null
                    && dateTo != null
                    && !dateFrom.isBefore(dateTo)) {
                throw NotificationException.validationFailed();
            }
            return new NotificationQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    parseEnum(readStatusValue, ReadStatus.class),
                    parseEnum(categoryValue, NotificationCategory.class),
                    dateFrom,
                    dateTo
            );
        } catch (NotificationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw NotificationException.validationFailed();
        }
    }

    private static Instant parseInstant(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.trim())
                    .toInstant()
                    .truncatedTo(ChronoUnit.MILLIS);
        } catch (DateTimeParseException exception) {
            throw NotificationException.validationFailed();
        }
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
            throw NotificationException.validationFailed();
        }
    }
}
