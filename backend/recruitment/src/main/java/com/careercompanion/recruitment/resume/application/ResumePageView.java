package com.careercompanion.recruitment.resume.application;

import java.util.List;

public record ResumePageView(
        List<ResumeSummaryView> items,
        int page,
        int size,
        long total
) {
}
