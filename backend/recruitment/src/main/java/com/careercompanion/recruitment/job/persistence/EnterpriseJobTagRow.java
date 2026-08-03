package com.careercompanion.recruitment.job.persistence;

public record EnterpriseJobTagRow(
        String normalizedValue,
        String displayValue,
        int sortOrder
) {
}
