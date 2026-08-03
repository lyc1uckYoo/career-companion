package com.careercompanion.recruitment.resume.persistence;

import com.careercompanion.recruitment.resume.domain.EmploymentType;

public record ResumeExperienceRow(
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
