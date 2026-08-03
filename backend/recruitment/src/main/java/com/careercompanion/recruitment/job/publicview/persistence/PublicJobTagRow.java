package com.careercompanion.recruitment.job.publicview.persistence;

public record PublicJobTagRow(
        long jobId,
        String normalizedValue,
        String displayValue,
        int sortOrder
) {
}
