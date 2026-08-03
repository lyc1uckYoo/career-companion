package com.careercompanion.recruitment.resume.domain;

public final class ResumeCompleteness {

    private ResumeCompleteness() {
    }

    public static int calculate(
            String name,
            String phone,
            String email,
            String targetPosition,
            int educationCount,
            int experienceCount,
            int skillCount
    ) {
        int score = 0;
        score += hasText(name) ? 10 : 0;
        score += hasText(phone) ? 10 : 0;
        score += hasText(email) ? 10 : 0;
        score += hasText(targetPosition) ? 10 : 0;
        score += educationCount > 0 ? 20 : 0;
        score += experienceCount > 0 ? 20 : 0;
        score += skillCount > 0 ? 20 : 0;
        return score;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
