package com.careercompanion.recruitment.resume.application;

public record ResumeEducationCommand(
        String schoolName,
        String majorName,
        String degree,
        String startMonth,
        String endMonth,
        boolean current,
        String description
) {

    public ResumeEducationCommand {
        schoolName = requiredTrim(schoolName);
        majorName = requiredTrim(majorName);
        degree = nullableTrim(degree);
        startMonth = requiredTrim(startMonth);
        endMonth = nullableTrim(endMonth);
        description = nullableTrim(description);
        validatePeriod(startMonth, endMonth, current);
    }

    private static void validatePeriod(String startMonth, String endMonth, boolean current) {
        if (current && endMonth != null) {
            throw ResumeException.validation(
                    "Current education must not have an end month"
            );
        }
        if (endMonth != null && endMonth.compareTo(startMonth) < 0) {
            throw ResumeException.validation(
                    "Education end month must not be before start month"
            );
        }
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
