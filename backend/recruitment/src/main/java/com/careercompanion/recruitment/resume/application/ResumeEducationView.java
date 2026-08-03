package com.careercompanion.recruitment.resume.application;

public record ResumeEducationView(
        long id,
        String schoolName,
        String majorName,
        String degree,
        String startMonth,
        String endMonth,
        boolean current,
        String description,
        int sortOrder
) {
}
