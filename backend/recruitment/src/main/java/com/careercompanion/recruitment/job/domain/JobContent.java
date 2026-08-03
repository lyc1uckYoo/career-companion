package com.careercompanion.recruitment.job.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.careercompanion.recruitment.job.domain.JobViolation.CONTENT_INCOMPLETE;
import static com.careercompanion.recruitment.job.domain.JobViolation.CONTENT_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.TAG_INVALID;
import static com.careercompanion.recruitment.job.domain.JobViolation.TAG_LIMIT_EXCEEDED;

public record JobContent(
        String title,
        EmploymentType employmentType,
        String city,
        String address,
        Integer salaryMin,
        Integer salaryMax,
        String salaryDescription,
        ExperienceLevel experienceLevel,
        EducationLevel educationLevel,
        String majorRequirement,
        String description,
        String requirements,
        String responsibilities,
        boolean urgent,
        Instant expiresAt,
        List<JobTag> tags
) {

    public JobContent {
        title = requiredText(title, 2, 100);
        city = optionalText(city, 1, 50);
        address = optionalText(address, 1, 255);
        salaryDescription = optionalText(salaryDescription, 1, 100);
        majorRequirement = optionalText(majorRequirement, 1, 255);
        description = optionalText(description, 10, 5000);
        requirements = optionalText(requirements, 10, 5000);
        responsibilities = optionalText(responsibilities, 1, 5000);
        validateSalary(salaryMin, salaryMax);
        tags = validateTags(tags);
    }

    public static JobContent create(
            String title,
            EmploymentType employmentType,
            String city,
            String address,
            Integer salaryMin,
            Integer salaryMax,
            String salaryDescription,
            ExperienceLevel experienceLevel,
            EducationLevel educationLevel,
            String majorRequirement,
            String description,
            String requirements,
            String responsibilities,
            boolean urgent,
            Instant expiresAt,
            List<String> rawTags
    ) {
        return new JobContent(
                title,
                employmentType,
                city,
                address,
                salaryMin,
                salaryMax,
                salaryDescription,
                experienceLevel,
                educationLevel,
                majorRequirement,
                description,
                requirements,
                responsibilities,
                urgent,
                expiresAt,
                JobTag.normalizeAll(rawTags)
        );
    }

    public void requireComplete() {
        if (employmentType == null
                || city == null
                || experienceLevel == null
                || educationLevel == null
                || description == null
                || requirements == null
                || ((salaryMin == null || salaryMax == null)
                    && salaryDescription == null)) {
            throw violation(CONTENT_INCOMPLETE);
        }
    }

    public JobContent withExpiresAt(Instant newExpiresAt) {
        return new JobContent(
                title,
                employmentType,
                city,
                address,
                salaryMin,
                salaryMax,
                salaryDescription,
                experienceLevel,
                educationLevel,
                majorRequirement,
                description,
                requirements,
                responsibilities,
                urgent,
                newExpiresAt,
                tags
        );
    }

    private static String requiredText(String value, int min, int max) {
        String normalized = optionalText(value, min, max);
        if (normalized == null) {
            throw violation(CONTENT_INVALID);
        }
        return normalized;
    }

    private static String optionalText(String value, int min, int max) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() < min || normalized.length() > max) {
            throw violation(CONTENT_INVALID);
        }
        return normalized;
    }

    private static void validateSalary(Integer salaryMin, Integer salaryMax) {
        if (salaryMin == null && salaryMax == null) {
            return;
        }
        if (salaryMin == null
                || salaryMax == null
                || salaryMin < 0
                || salaryMax < salaryMin
                || salaryMax > 1_000_000) {
            throw violation(CONTENT_INVALID);
        }
    }

    private static List<JobTag> validateTags(List<JobTag> tags) {
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }
        if (tags.size() > 10) {
            throw violation(TAG_LIMIT_EXCEEDED);
        }

        Set<String> normalized = new HashSet<>();
        for (int index = 0; index < tags.size(); index++) {
            JobTag tag = tags.get(index);
            if (tag == null) {
                throw violation(TAG_INVALID);
            }
            if (tag.sortOrder() != index || !normalized.add(tag.normalizedValue())) {
                throw violation(TAG_INVALID);
            }
        }
        return List.copyOf(tags);
    }

    private static JobRuleException violation(JobViolation violation) {
        return new JobRuleException(violation);
    }
}
