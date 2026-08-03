package com.careercompanion.recruitment.notification.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.AUDIENCE_INVALID;
import static com.careercompanion.recruitment.notification.domain.AnnouncementViolation.CONTENT_INVALID;

public record AnnouncementContent(
        String title,
        String content,
        AnnouncementAudienceType audienceType,
        Long targetPrincipalId
) {

    public AnnouncementContent {
        title = normalize(title, 2, 100);
        content = normalize(content, 2, 2000);
        Objects.requireNonNull(audienceType, "audienceType");
        boolean validTarget = audienceType.targeted()
                ? targetPrincipalId != null && targetPrincipalId > 0
                : targetPrincipalId == null;
        if (!validTarget) {
            throw new AnnouncementRuleException(AUDIENCE_INVALID);
        }
    }

    public String canonicalJson() {
        return "{\"title\":\""
                + escapeJson(title)
                + "\",\"content\":\""
                + escapeJson(content)
                + "\",\"audienceType\":\""
                + audienceType.name()
                + "\",\"targetPrincipalId\":"
                + (targetPrincipalId == null ? "null" : targetPrincipalId)
                + "}";
    }

    public String contentHash() {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(
                    canonicalJson().getBytes(StandardCharsets.UTF_8)
            );
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static String normalize(
            String value,
            int minimum,
            int maximum
    ) {
        if (value == null) {
            throw new AnnouncementRuleException(CONTENT_INVALID);
        }
        String normalized = value.trim();
        int length = normalized.codePointCount(0, normalized.length());
        if (length < minimum || length > maximum) {
            throw new AnnouncementRuleException(CONTENT_INVALID);
        }
        return normalized;
    }

    private static String escapeJson(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 16);
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character <= 0x1F) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }
        return escaped.toString();
    }
}
