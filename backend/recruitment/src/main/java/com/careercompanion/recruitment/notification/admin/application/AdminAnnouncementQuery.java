package com.careercompanion.recruitment.notification.admin.application;

import com.careercompanion.recruitment.notification.domain.AnnouncementAudienceType;
import com.careercompanion.recruitment.notification.domain.AnnouncementStatus;

import java.util.Locale;

public record AdminAnnouncementQuery(
        int page,
        int size,
        int offset,
        AnnouncementStatus status,
        AnnouncementAudienceType audienceType,
        String keyword
) {

    public static AdminAnnouncementQuery parse(
            String pageValue,
            String sizeValue,
            String statusValue,
            String audienceTypeValue,
            String keywordValue
    ) {
        try {
            int page = Integer.parseInt(pageValue);
            int size = Integer.parseInt(sizeValue);
            if (page < 1 || size < 1 || size > 100) {
                throw AdminAnnouncementException.validationFailed();
            }
            return new AdminAnnouncementQuery(
                    page,
                    size,
                    Math.multiplyExact(page - 1, size),
                    parseEnum(statusValue, AnnouncementStatus.class),
                    parseEnum(
                            audienceTypeValue,
                            AnnouncementAudienceType.class
                    ),
                    escapeLike(normalizeKeyword(keywordValue))
            );
        } catch (AdminAnnouncementException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw AdminAnnouncementException.validationFailed();
        }
    }

    private static String normalizeKeyword(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < 1 || length > 100) {
            throw AdminAnnouncementException.validationFailed();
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
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw AdminAnnouncementException.validationFailed();
        }
        try {
            return Enum.valueOf(
                    enumType,
                    normalized.toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw AdminAnnouncementException.validationFailed();
        }
    }
}
