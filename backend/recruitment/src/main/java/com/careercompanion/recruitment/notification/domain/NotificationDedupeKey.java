package com.careercompanion.recruitment.notification.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

public record NotificationDedupeKey(
        String canonicalText,
        String sha256
) {

    public static NotificationDedupeKey create(
            NotificationRecipientType recipientType,
            long recipientId,
            NotificationType notificationType,
            NotificationSourceType sourceType,
            long sourceId,
            long sourceVersion
    ) {
        Objects.requireNonNull(recipientType, "recipientType");
        Objects.requireNonNull(notificationType, "notificationType");
        Objects.requireNonNull(sourceType, "sourceType");
        if (recipientId <= 0 || sourceId <= 0 || sourceVersion < 0) {
            throw new IllegalArgumentException("notification dedupe IDs are invalid");
        }
        if (notificationType.sourceType() != sourceType) {
            throw new IllegalArgumentException(
                    "notification type and source type do not match"
            );
        }
        String canonical = recipientType.name()
                + ":"
                + recipientId
                + ":"
                + notificationType.name()
                + ":"
                + sourceType.name()
                + ":"
                + sourceId
                + ":"
                + sourceVersion;
        return new NotificationDedupeKey(canonical, sha256(canonical));
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(
                    value.getBytes(StandardCharsets.UTF_8)
            );
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
