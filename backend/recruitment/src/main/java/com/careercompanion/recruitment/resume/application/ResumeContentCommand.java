package com.careercompanion.recruitment.resume.application;

import com.careercompanion.recruitment.resume.domain.ResumeCompleteness;
import com.careercompanion.recruitment.resume.domain.ResumeTemplateCode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public record ResumeContentCommand(
        String title,
        String description,
        ResumeTemplateCode templateCode,
        String name,
        String phone,
        String email,
        String targetPosition,
        String avatarUrl,
        List<ResumeEducationCommand> education,
        List<ResumeExperienceCommand> experience,
        List<String> skills
) {

    public ResumeContentCommand {
        title = requiredTrim(title);
        description = nullableTrim(description);
        if (templateCode == null) {
            throw ResumeException.validation("Resume template is required");
        }
        name = requiredTrim(name);
        phone = requiredTrim(phone);
        email = requiredTrim(email).toLowerCase(Locale.ROOT);
        targetPosition = nullableTrim(targetPosition);
        avatarUrl = nullableTrim(avatarUrl);
        education = immutableCopy(education, "Education list is required");
        experience = immutableCopy(experience, "Experience list is required");
        skills = normalizeSkills(skills);
    }

    public int completeness() {
        return ResumeCompleteness.calculate(
                name,
                phone,
                email,
                targetPosition,
                education.size(),
                experience.size(),
                skills.size()
        );
    }

    private static <T> List<T> immutableCopy(List<T> values, String message) {
        if (values == null) {
            throw ResumeException.validation(message);
        }
        if (values.stream().anyMatch(value -> value == null)) {
            throw ResumeException.validation("Resume list items must not be null");
        }
        return List.copyOf(values);
    }

    private static List<String> normalizeSkills(List<String> values) {
        if (values == null) {
            throw ResumeException.validation("Skill list is required");
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String value : values) {
            String normalized = requiredTrim(value);
            unique.putIfAbsent(normalized.toLowerCase(Locale.ROOT), normalized);
        }
        if (unique.size() > 30) {
            throw ResumeException.validation("A resume supports at most 30 skills");
        }
        return List.copyOf(new ArrayList<>(unique.values()));
    }

    private static String requiredTrim(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw ResumeException.validation("Required resume field is blank");
        }
        return value.trim();
    }

    private static String nullableTrim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
