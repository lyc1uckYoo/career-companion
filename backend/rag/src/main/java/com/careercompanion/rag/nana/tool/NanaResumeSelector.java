package com.careercompanion.rag.nana.tool;

import com.careercompanion.recruitment.resume.application.ApplicantResumeService;
import com.careercompanion.recruitment.resume.application.ResumeSummaryView;
import com.careercompanion.recruitment.resume.domain.ResumeStatus;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
@Profile("identity")
public class NanaResumeSelector {

    private final ApplicantResumeService resumeService;

    public NanaResumeSelector(ApplicantResumeService resumeService) {
        this.resumeService = resumeService;
    }

    public Selection select(
            long applicantId,
            JsonNode arguments
    ) {
        List<ResumeSummaryView> resumes = resumeService
                .list(applicantId, 1, 20)
                .items();
        JsonNode resumeId = arguments.get("resumeId");
        if (resumeId != null && !resumeId.isNull()) {
            if (!resumeId.canConvertToLong()
                    || resumeId.longValue() <= 0) {
                throw new IllegalArgumentException("resumeId");
            }
            long id = resumeId.longValue();
            return Selection.selected(resumes.stream()
                    .filter(item -> item.id() == id)
                    .findFirst()
                    .orElseThrow());
        }
        String requestedTitle = text(arguments, "resumeTitle");
        if (requestedTitle != null) {
            String normalized =
                    requestedTitle.toLowerCase(Locale.ROOT);
            return Selection.selected(resumes.stream()
                    .filter(item -> item.title() != null
                            && item.title().trim()
                            .toLowerCase(Locale.ROOT)
                            .equals(normalized))
                    .findFirst()
                    .orElseThrow());
        }
        ResumeSummaryView defaultResume = resumes.stream()
                .filter(ResumeSummaryView::defaultResume)
                .findFirst()
                .orElse(null);
        if (defaultResume != null) {
            return Selection.selected(defaultResume);
        }
        List<ResumeSummaryView> active = resumes.stream()
                .filter(item -> item.status() == ResumeStatus.ACTIVE)
                .toList();
        if (active.size() == 1) {
            return Selection.selected(active.get(0));
        }
        List<Choice> choices = (active.isEmpty()
                ? resumes
                : active).stream()
                .map(item -> new Choice(
                        item.id(),
                        item.title(),
                        item.defaultResume(),
                        item.completeness()
                ))
                .toList();
        return Selection.choose(choices);
    }

    private String text(JsonNode arguments, String field) {
        JsonNode value = arguments.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException(field);
        }
        return value.asText().trim();
    }

    public record Selection(
            ResumeSummaryView resume,
            boolean required,
            List<Choice> options
    ) {
        private static Selection selected(
                ResumeSummaryView resume
        ) {
            return new Selection(resume, false, List.of());
        }

        private static Selection choose(List<Choice> options) {
            return new Selection(
                    null,
                    true,
                    List.copyOf(options)
            );
        }
    }

    public record Choice(
            long resumeId,
            String title,
            boolean defaultResume,
            int completeness
    ) {
    }
}
