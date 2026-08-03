package com.careercompanion.recruitment.job.publicview.application;

import com.careercompanion.recruitment.job.domain.EffectiveVisibility;
import com.careercompanion.recruitment.job.domain.JobContent;
import com.careercompanion.recruitment.job.domain.JobState;
import com.careercompanion.recruitment.job.domain.JobTag;
import com.careercompanion.recruitment.job.domain.JobVisibilityPolicy;
import com.careercompanion.recruitment.job.publicview.persistence.PublicJobMapper;
import com.careercompanion.recruitment.job.publicview.persistence.PublicJobRow;
import com.careercompanion.recruitment.job.publicview.persistence.PublicJobTagRow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@Profile("identity")
public class PublicJobQueryService {

    private static final int DESCRIPTION_EXCERPT_CODE_POINTS = 160;

    private final PublicJobMapper mapper;
    private final Clock clock;

    @Autowired
    public PublicJobQueryService(PublicJobMapper mapper) {
        this(mapper, Clock.systemUTC());
    }

    PublicJobQueryService(PublicJobMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PublicJobPageView list(PublicJobQuery query) {
        Objects.requireNonNull(query, "query");
        Instant now = clock.instant();
        long total = mapper.count(query, now);
        if (query.offset() >= total) {
            return new PublicJobPageView(
                    List.of(),
                    query.page(),
                    query.size(),
                    total
            );
        }
        List<PublicJobRow> rows = mapper.findPage(query, now);
        Map<Long, List<PublicJobTagRow>> tags = tagsByJob(rows);
        List<PublicJobSummaryView> items = rows.stream()
                .map(row -> {
                    List<PublicJobTagRow> jobTags = tags.getOrDefault(
                            row.jobId(),
                            List.of()
                    );
                    requireVisible(row, jobTags, now);
                    return toSummary(row, jobTags);
                })
                .toList();
        return new PublicJobPageView(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public PublicJobDetailView get(long jobId) {
        if (jobId <= 0) {
            throw PublicJobException.notFound();
        }
        Instant now = clock.instant();
        PublicJobRow row = mapper.findVisibleById(jobId, now);
        if (row == null) {
            throw PublicJobException.notFound();
        }
        List<PublicJobTagRow> tags = mapper.findTagsByJobIds(List.of(jobId));
        requireVisible(row, tags, now);
        return toDetail(row, tags);
    }

    @Transactional(readOnly = true)
    public List<PublicJobDetailView> matchingCandidates(
            PublicJobQuery query
    ) {
        Objects.requireNonNull(query, "query");
        Instant now = clock.instant();
        List<PublicJobRow> rows = mapper.findPage(query, now);
        Map<Long, List<PublicJobTagRow>> tags = tagsByJob(rows);
        return rows.stream().map(row -> {
            List<PublicJobTagRow> jobTags = tags.getOrDefault(
                    row.jobId(),
                    List.of()
            );
            requireVisible(row, jobTags, now);
            return toDetail(row, jobTags);
        }).toList();
    }

    @Transactional(readOnly = true)
    public PublicJobSummaryView summary(long jobId) {
        if (jobId <= 0) {
            throw PublicJobException.notFound();
        }
        Instant now = clock.instant();
        PublicJobRow row = mapper.findVisibleById(jobId, now);
        if (row == null) {
            throw PublicJobException.notFound();
        }
        List<PublicJobTagRow> tags = mapper.findTagsByJobIds(List.of(jobId));
        requireVisible(row, tags, now);
        return toSummary(row, tags);
    }

    @Transactional(readOnly = true)
    public List<PublicJobSummaryView> related(long jobId, int limit) {
        if (limit < 1 || limit > 20) {
            throw PublicJobException.validationFailed();
        }
        get(jobId);
        Instant now = clock.instant();
        List<PublicJobRow> rows = mapper.findRelated(jobId, limit, now);
        Map<Long, List<PublicJobTagRow>> tags = tagsByJob(rows);
        return rows.stream().map(row -> {
            List<PublicJobTagRow> jobTags = tags.getOrDefault(row.jobId(), List.of());
            requireVisible(row, jobTags, now);
            return toSummary(row, jobTags);
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<PublicJobOptionView> options(
            Long companyId, String keywords, int limit) {
        if ((companyId != null && companyId <= 0) || limit < 1 || limit > 50
                || (keywords != null && keywords.codePointCount(0, keywords.length()) > 100)) {
            throw PublicJobException.validationFailed();
        }
        String normalized = keywords == null || keywords.isBlank() ? null : keywords.trim();
        return mapper.findOptions(companyId, normalized, limit, clock.instant());
    }

    private Map<Long, List<PublicJobTagRow>> tagsByJob(
            List<PublicJobRow> rows
    ) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<PublicJobTagRow>> grouped = new LinkedHashMap<>();
        mapper.findTagsByJobIds(
                rows.stream().map(PublicJobRow::jobId).toList()
        ).forEach(tag -> grouped.computeIfAbsent(
                tag.jobId(),
                ignored -> new java.util.ArrayList<>()
        ).add(tag));
        return grouped;
    }

    private PublicJobSummaryView toSummary(
            PublicJobRow row,
            List<PublicJobTagRow> tags
    ) {
        return new PublicJobSummaryView(
                row.jobId(),
                row.companyId(),
                row.companyName(),
                row.companyLogoUrl(),
                row.title(),
                row.employmentType(),
                row.city(),
                row.salaryMin(),
                row.salaryMax(),
                row.salaryDescription(),
                row.experienceLevel(),
                row.educationLevel(),
                tags.stream().map(PublicJobTagRow::displayValue).toList(),
                excerpt(row.description()),
                row.urgent(),
                row.publishedAt(),
                row.expiresAt()
        );
    }

    private PublicJobDetailView toDetail(
            PublicJobRow row,
            List<PublicJobTagRow> tags
    ) {
        return new PublicJobDetailView(
                row.jobId(),
                row.companyId(),
                row.companyName(),
                row.companyLogoUrl(),
                row.title(),
                row.employmentType(),
                row.city(),
                row.address(),
                row.salaryMin(),
                row.salaryMax(),
                row.salaryDescription(),
                row.experienceLevel(),
                row.educationLevel(),
                row.majorRequirement(),
                tags.stream().map(PublicJobTagRow::displayValue).toList(),
                row.description(),
                row.requirements(),
                row.responsibilities(),
                row.urgent(),
                row.publishedAt(),
                row.expiresAt()
        );
    }

    private void requireVisible(
            PublicJobRow row,
            List<PublicJobTagRow> tags,
            Instant now
    ) {
        EffectiveVisibility visibility = JobVisibilityPolicy.evaluate(
                toState(row, tags),
                row.companyReviewStatus(),
                row.accountStatus(),
                now
        );
        if (visibility != EffectiveVisibility.VISIBLE) {
            throw new IllegalStateException(
                    "Public job mapper returned a non-visible row"
            );
        }
    }

    private JobState toState(
            PublicJobRow row,
            List<PublicJobTagRow> tags
    ) {
        JobContent content = new JobContent(
                row.title(),
                row.employmentType(),
                row.city(),
                row.address(),
                row.salaryMin(),
                row.salaryMax(),
                row.salaryDescription(),
                row.experienceLevel(),
                row.educationLevel(),
                row.majorRequirement(),
                row.description(),
                row.requirements(),
                row.responsibilities(),
                row.urgent(),
                row.expiresAt(),
                tags.stream().map(tag -> new JobTag(
                        tag.normalizedValue(),
                        tag.displayValue(),
                        tag.sortOrder()
                )).toList()
        );
        return new JobState(
                row.lifecycleStatus(),
                row.version(),
                row.contentVersion(),
                row.submittedContentVersion(),
                row.approvedContentVersion(),
                row.submittedAt(),
                row.publishedAt(),
                row.offlineAt(),
                content
        );
    }

    private String excerpt(String description) {
        if (description == null) {
            return null;
        }
        int codePoints = description.codePointCount(0, description.length());
        if (codePoints <= DESCRIPTION_EXCERPT_CODE_POINTS) {
            return description;
        }
        int end = description.offsetByCodePoints(
                0,
                DESCRIPTION_EXCERPT_CODE_POINTS
        );
        return description.substring(0, end);
    }
}
