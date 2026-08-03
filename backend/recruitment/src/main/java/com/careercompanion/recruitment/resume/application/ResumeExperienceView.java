package com.careercompanion.recruitment.resume.application;

import com.careercompanion.recruitment.resume.domain.EmploymentType;

public record ResumeExperienceView(
        long id,
        String companyName,
        String position,
        EmploymentType employmentType,
        String startMonth,
        String endMonth,
        boolean current,
        String description,
        int sortOrder
) {
}
