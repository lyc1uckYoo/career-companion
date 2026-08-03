package com.careercompanion.recruitment.job.publicview.application;

public record PublicJobOptionView(
        long id,
        String title,
        long companyId,
        String companyName
) {
}
