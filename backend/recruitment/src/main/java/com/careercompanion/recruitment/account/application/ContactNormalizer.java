package com.careercompanion.recruitment.account.application;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.IDN;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
@Profile("identity")
public class ContactNormalizer {

    private static final Pattern MAINLAND_PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern INTERNATIONAL_PHONE =
            Pattern.compile("^\\+[1-9]\\d{5,14}$");
    private static final Pattern EMAIL = Pattern.compile(
            "^[^\\s@]{1,64}@[^\\s@.]+(?:\\.[^\\s@.]+)+$"
    );

    public String normalizePhone(String value, boolean nullable) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            if (nullable) {
                return null;
            }
            throw AccountAuxiliaryException.validation();
        }
        if (MAINLAND_PHONE.matcher(trimmed).matches()) {
            return "+86" + trimmed;
        }
        if (!INTERNATIONAL_PHONE.matcher(trimmed).matches()) {
            throw AccountAuxiliaryException.validation();
        }
        return trimmed;
    }

    public String normalizeEmail(String value, boolean nullable) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            if (nullable) {
                return null;
            }
            throw AccountAuxiliaryException.validation();
        }
        String normalized = Normalizer.normalize(trimmed, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT);
        if (normalized.length() > 128 || !EMAIL.matcher(normalized).matches()) {
            throw AccountAuxiliaryException.validation();
        }
        String[] parts = normalized.split("@", 2);
        try {
            String asciiDomain = IDN.toASCII(parts[1], IDN.USE_STD3_ASCII_RULES)
                    .toLowerCase(Locale.ROOT);
            normalized = parts[0] + "@" + asciiDomain;
        }
        catch (IllegalArgumentException exception) {
            throw AccountAuxiliaryException.validation();
        }
        if (normalized.length() > 128 || !EMAIL.matcher(normalized).matches()) {
            throw AccountAuxiliaryException.validation();
        }
        return normalized;
    }

    public String normalize(ContactType type, String value, boolean nullable) {
        if (type == null) {
            throw AccountAuxiliaryException.validation();
        }
        return type == ContactType.PHONE
                ? normalizePhone(value, nullable)
                : normalizeEmail(value, nullable);
    }

    public String mask(ContactType type, String normalized) {
        if (normalized == null) {
            return null;
        }
        if (type == ContactType.PHONE) {
            String digits = normalized.substring(1);
            int maskLength = Math.max(1, digits.length() - 4);
            return "+" + "*".repeat(maskLength)
                    + digits.substring(Math.max(0, digits.length() - 4));
        }
        String[] parts = normalized.split("@", 2);
        int firstCodePoint = parts[0].codePointAt(0);
        return new String(Character.toChars(firstCodePoint)) + "***@" + parts[1];
    }

    public String legacyPhoneCandidate(String normalized) {
        return normalized.startsWith("+86") && normalized.length() == 14
                ? normalized.substring(3)
                : normalized;
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    public enum ContactType {
        PHONE,
        EMAIL
    }
}
