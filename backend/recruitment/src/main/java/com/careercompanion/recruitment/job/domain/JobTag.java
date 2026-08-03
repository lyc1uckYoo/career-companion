package com.careercompanion.recruitment.job.domain;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.careercompanion.recruitment.job.domain.JobViolation.TAG_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.TAG_LIMIT_EXCEEDED;

public record JobTag(String normalizedValue, String displayValue, int sortOrder) {

    public JobTag {
        String normalizedDisplay = normalizeDisplay(displayValue);
        String expectedNormalized = normalizedDisplay.toLowerCase(Locale.ROOT);
        if (normalizedValue == null
                || !expectedNormalized.equals(normalizedValue)
                || expectedNormalized.length() > 64
                || sortOrder < 0
                || sortOrder > 9) {
            throw violation(TAG_INVALID);
        }
        displayValue = normalizedDisplay;
        normalizedValue = expectedNormalized;
    }

    public static List<JobTag> normalizeAll(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return List.of();
        }

        Map<String, String> unique = new LinkedHashMap<>();
        for (String rawTag : rawTags) {
            String display = normalizeDisplay(rawTag);
            unique.putIfAbsent(display.toLowerCase(Locale.ROOT), display);
        }
        if (unique.size() > 10) {
            throw violation(TAG_LIMIT_EXCEEDED);
        }

        List<JobTag> tags = new ArrayList<>(unique.size());
        int order = 0;
        for (Map.Entry<String, String> entry : unique.entrySet()) {
            tags.add(new JobTag(entry.getKey(), entry.getValue(), order++));
        }
        return List.copyOf(tags);
    }

    private static String normalizeDisplay(String value) {
        if (value == null) {
            throw violation(TAG_INVALID);
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .trim()
                .replaceAll("\\s+", " ");
        if (normalized.isEmpty() || normalized.length() > 64) {
            throw violation(TAG_INVALID);
        }
        return normalized;
    }

    private static JobRuleException violation(JobViolation violation) {
        return new JobRuleException(violation);
    }
}
