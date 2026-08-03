package com.careercompanion.recruitment.resume.persistence;

public record ResumeEducationRow(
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
