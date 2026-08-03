package com.careercompanion.recruitment.workspace.application;

import com.careercompanion.recruitment.workspace.persistence.WorkspaceMapper;
import com.careercompanion.recruitment.workspace.persistence.WorkspaceMapper.NewNoteRow;
import com.careercompanion.recruitment.workspace.web.NoteRequest;
import com.careercompanion.recruitment.workspace.web.RecapRequest;
import com.careercompanion.recruitment.workspace.web.WorkspaceUpdateRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Profile("identity")
public class WorkspaceService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final Set<String> OUTCOMES = Set.of(
            "NO_OFFER",
            "ONBOARDED",
            "COMPANY_REJECTED",
            "APPLICANT_DECLINED"
    );
    private static final Set<String> STATUSES = Set.of(
            "SUBMITTED", "SCREENING", "INTERVIEW", "OFFER", "REJECTED", "WITHDRAWN"
    );

    private final WorkspaceMapper mapper;

    public WorkspaceService(WorkspaceMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public WorkspaceViews.Workspace get(long applicantId, long applicationId) {
        WorkspaceMapper.WorkspaceRow row = requireOwned(applicantId, applicationId, false);
        return toWorkspace(row, mapper.findNotes(applicantId, applicationId));
    }

    @Transactional
    public WorkspaceViews.Workspace update(
            long applicantId,
            long applicationId,
            WorkspaceUpdateRequest request
    ) {
        validateWorkspaceRequest(request);
        WorkspaceMapper.WorkspaceRow current = requireOwned(applicantId, applicationId, true);
        String remark = request.remarkPresent() ? normalizeRemark(request.remark()) : null;
        Instant reminder = request.reminderAt();
        if (request.reminderAtPresent() && reminder != null && !reminder.isAfter(Instant.now())) {
            throw WorkspaceException.validation();
        }
        if (current.recapOutcome() != null && request.reminderAtPresent() && reminder != null) {
            throw WorkspaceException.recapCompleted();
        }

        if (current.workspaceVersion() == null) {
            if (request.version() != 0) {
                throw WorkspaceException.workspaceConflict();
            }
            try {
                mapper.insertWorkspace(
                        applicationId,
                        request.remarkPresent() ? remark : null,
                        request.reminderAtPresent() ? reminder : null
                );
            }
            catch (DuplicateKeyException exception) {
                throw WorkspaceException.workspaceConflict();
            }
        }
        else {
            if (!current.workspaceVersion().equals(request.version())) {
                throw WorkspaceException.workspaceConflict();
            }
            int updated = mapper.updateWorkspace(
                    applicationId,
                    request.version(),
                    request.remarkPresent(),
                    remark,
                    request.reminderAtPresent(),
                    reminder
            );
            if (updated != 1) {
                throw WorkspaceException.workspaceConflict();
            }
        }
        return get(applicantId, applicationId);
    }

    @Transactional
    public WorkspaceViews.Workspace completeRecap(
            long applicantId,
            long applicationId,
            RecapRequest request
    ) {
        if (request == null
                || request.version() == null
                || request.version() < 0
                || request.outcome() == null) {
            throw WorkspaceException.validation();
        }
        String outcome = request.outcome().trim().toUpperCase(Locale.ROOT);
        if (!OUTCOMES.contains(outcome)) {
            throw WorkspaceException.validation();
        }
        WorkspaceMapper.WorkspaceRow current = requireOwned(applicantId, applicationId, true);
        if (!outcomeAllowed(current.applicationStatus(), outcome)) {
            throw WorkspaceException.recapStatusConflict();
        }
        if (current.recapOutcome() != null) {
            throw WorkspaceException.recapCompleted();
        }
        Instant completedAt = Instant.now();
        if (current.workspaceVersion() == null) {
            if (request.version() != 0) {
                throw WorkspaceException.workspaceConflict();
            }
            try {
                mapper.insertRecap(applicationId, outcome, completedAt);
            }
            catch (DuplicateKeyException exception) {
                throw WorkspaceException.workspaceConflict();
            }
        }
        else {
            if (!current.workspaceVersion().equals(request.version())) {
                throw WorkspaceException.workspaceConflict();
            }
            int updated = mapper.completeRecap(
                    applicationId,
                    request.version(),
                    outcome,
                    completedAt
            );
            if (updated != 1) {
                WorkspaceMapper.WorkspaceRow latest =
                        requireOwned(applicantId, applicationId, true);
                if (latest.recapOutcome() != null) {
                    throw WorkspaceException.recapCompleted();
                }
                throw WorkspaceException.workspaceConflict();
            }
        }
        return get(applicantId, applicationId);
    }

    @Transactional
    public WorkspaceViews.Note createNote(
            long applicantId,
            long applicationId,
            NoteRequest request
    ) {
        if (request == null || request.version() != null) {
            throw WorkspaceException.validation();
        }
        String content = normalizeContent(request.content());
        requireOwned(applicantId, applicationId, true);
        NewNoteRow inserted = new NewNoteRow(applicationId, content);
        mapper.insertNote(inserted);
        WorkspaceMapper.OwnedNoteRow row = mapper.findOwnedNote(
                applicantId,
                applicationId,
                inserted.getId()
        );
        return toNote(row);
    }

    @Transactional
    public WorkspaceViews.Note updateNote(
            long applicantId,
            long applicationId,
            long noteId,
            NoteRequest request
    ) {
        if (request == null || request.version() == null || request.version() < 0) {
            throw WorkspaceException.validation();
        }
        String content = normalizeContent(request.content());
        requireOwned(applicantId, applicationId, true);
        WorkspaceMapper.OwnedNoteRow current = mapper.findOwnedNote(
                applicantId,
                applicationId,
                noteId
        );
        if (current == null) {
            throw WorkspaceException.noteNotFound();
        }
        if (current.version() != request.version()) {
            throw WorkspaceException.noteConflict();
        }
        if (mapper.updateNote(applicationId, noteId, content, request.version()) != 1) {
            throw WorkspaceException.noteConflict();
        }
        return toNote(mapper.findOwnedNote(applicantId, applicationId, noteId));
    }

    @Transactional
    public void deleteNote(
            long applicantId,
            long applicationId,
            long noteId,
            Integer version
    ) {
        if (version == null || version < 0) {
            throw WorkspaceException.validation();
        }
        requireOwned(applicantId, applicationId, true);
        WorkspaceMapper.OwnedNoteRow current = mapper.findOwnedNote(
                applicantId,
                applicationId,
                noteId
        );
        if (current == null) {
            throw WorkspaceException.noteNotFound();
        }
        if (current.version() != version) {
            throw WorkspaceException.noteConflict();
        }
        if (mapper.deleteNote(applicationId, noteId, version) != 1) {
            throw WorkspaceException.noteConflict();
        }
    }

    @Transactional(readOnly = true)
    public WorkspaceViews.Dashboard dashboard(long applicantId) {
        Map<String, Long> counts = mapper.countStatuses(applicantId).stream()
                .collect(Collectors.toMap(
                        WorkspaceMapper.StatusCountRow::status,
                        WorkspaceMapper.StatusCountRow::count
                ));
        WorkspaceViews.StatusCounts statusCounts = new WorkspaceViews.StatusCounts(
                counts.getOrDefault("SUBMITTED", 0L),
                counts.getOrDefault("SCREENING", 0L),
                counts.getOrDefault("INTERVIEW", 0L),
                counts.getOrDefault("OFFER", 0L),
                counts.getOrDefault("REJECTED", 0L),
                counts.getOrDefault("WITHDRAWN", 0L)
        );
        long total = counts.values().stream().mapToLong(Long::longValue).sum();

        ZonedDateTime now = ZonedDateTime.now(BUSINESS_ZONE);
        ZonedDateTime thisWeekStart = now.toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay(BUSINESS_ZONE);
        ZonedDateTime nextWeekStart = thisWeekStart.plusWeeks(1);
        ZonedDateTime lastWeekStart = thisWeekStart.minusWeeks(1);
        long thisWeek = mapper.countSubmittedBetween(
                applicantId,
                thisWeekStart.toInstant(),
                nextWeekStart.toInstant()
        );
        long lastWeek = mapper.countSubmittedBetween(
                applicantId,
                lastWeekStart.toInstant(),
                thisWeekStart.toInstant()
        );
        long weeklyChange = lastWeek == 0L
                ? 0L
                : Math.round((thisWeek - lastWeek) * 100.0d / lastWeek);
        Instant nowInstant = now.toInstant();
        WorkspaceMapper.NextInterviewRow next = mapper.findNextInterview(
                applicantId,
                nowInstant
        );
        return new WorkspaceViews.Dashboard(
                statusCounts,
                total,
                thisWeek,
                lastWeek,
                weeklyChange,
                mapper.countScheduledInterviews(applicantId, nowInstant),
                next == null ? null : new WorkspaceViews.NextInterview(
                        next.interviewId(),
                        next.applicationId(),
                        next.jobTitle(),
                        next.companyName(),
                        next.scheduledStartAt(),
                        next.method()
                ),
                counts.getOrDefault("OFFER", 0L),
                mapper.countFavorites(applicantId),
                mapper.countNewFavorites(applicantId, nowInstant.minusSeconds(7L * 86_400L)),
                mapper.findRecent(applicantId).stream()
                        .map(row -> new WorkspaceViews.RecentApplication(
                                row.applicationId(),
                                row.status(),
                                row.jobTitle(),
                                row.companyName(),
                                row.updatedAt()
                        ))
                        .toList(),
                mapper.findReminders(applicantId, nowInstant).stream()
                        .map(row -> new WorkspaceViews.Reminder(
                                row.applicationId(),
                                row.status(),
                                row.jobTitle(),
                                row.companyName(),
                                row.reminderAt()
                        ))
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public List<WorkspaceViews.TrendPoint> trend(
            long applicantId,
            LocalDate begin,
            LocalDate end
    ) {
        if (begin == null
                || end == null
                || begin.isAfter(end)
                || end.toEpochDay() - begin.toEpochDay() + 1L > 93L) {
            throw WorkspaceException.validation();
        }
        Map<LocalDate, Long> rows = mapper.findTrend(
                applicantId,
                begin.atStartOfDay(BUSINESS_ZONE).toInstant(),
                end.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant()
        ).stream().collect(Collectors.toMap(
                WorkspaceMapper.TrendRow::day,
                WorkspaceMapper.TrendRow::count
        ));
        return begin.datesUntil(end.plusDays(1))
                .map(day -> new WorkspaceViews.TrendPoint(
                        day,
                        rows.getOrDefault(day, 0L)
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public WorkspaceViews.RecapPage recaps(
            long applicantId,
            int page,
            int size,
            String outcome,
            String keyword
    ) {
        if (page < 1 || size < 1 || size > 100) {
            throw WorkspaceException.validation();
        }
        String normalizedOutcome = normalizeOutcomeFilter(outcome);
        String normalizedKeyword = normalizeKeyword(keyword);
        int offset = Math.multiplyExact(page - 1, size);
        List<WorkspaceViews.RecapItem> items = mapper.findRecaps(
                applicantId,
                normalizedOutcome,
                normalizedKeyword,
                size,
                offset
        ).stream().map(row -> new WorkspaceViews.RecapItem(
                row.applicationId(),
                row.applicationStatus(),
                row.jobTitle(),
                row.companyName(),
                row.outcome(),
                row.completedAt(),
                row.remark()
        )).toList();
        return new WorkspaceViews.RecapPage(
                items,
                page,
                size,
                mapper.countRecaps(applicantId, normalizedOutcome, normalizedKeyword)
        );
    }

    @Transactional(readOnly = true)
    public WorkspaceViews.RecapSummary recapSummary(long applicantId) {
        long total = mapper.countCompletedRecaps(applicantId);
        long offers = mapper.countRecapsWithOffer(applicantId);
        long onboarded = mapper.countOnboardedRecaps(applicantId);
        long rate = total == 0L ? 0L : Math.round(offers * 100.0d / total);
        return new WorkspaceViews.RecapSummary(total, offers, onboarded, rate);
    }

    private WorkspaceMapper.WorkspaceRow requireOwned(
            long applicantId,
            long applicationId,
            boolean forUpdate
    ) {
        if (applicationId <= 0L) {
            throw WorkspaceException.applicationNotFound();
        }
        WorkspaceMapper.WorkspaceRow row = forUpdate
                ? mapper.findOwnedForUpdate(applicantId, applicationId)
                : mapper.findOwned(applicantId, applicationId);
        if (row == null) {
            throw WorkspaceException.applicationNotFound();
        }
        return row;
    }

    private WorkspaceViews.Workspace toWorkspace(
            WorkspaceMapper.WorkspaceRow row,
            List<WorkspaceMapper.NoteRow> notes
    ) {
        return new WorkspaceViews.Workspace(
                row.applicationId(),
                row.applicationStatus(),
                row.jobId(),
                row.jobTitle(),
                row.companyId(),
                row.companyName(),
                row.remark(),
                row.reminderAt(),
                row.recapOutcome(),
                row.recapCompletedAt(),
                row.workspaceVersion() == null ? 0 : row.workspaceVersion(),
                notes.stream().map(note -> new WorkspaceViews.Note(
                        note.id(),
                        note.content(),
                        note.version(),
                        note.createdAt(),
                        note.updatedAt()
                )).toList()
        );
    }

    private WorkspaceViews.Note toNote(WorkspaceMapper.OwnedNoteRow row) {
        if (row == null) {
            throw WorkspaceException.noteNotFound();
        }
        return new WorkspaceViews.Note(
                row.id(),
                row.content(),
                row.version(),
                row.createdAt(),
                row.updatedAt()
        );
    }

    private void validateWorkspaceRequest(WorkspaceUpdateRequest request) {
        if (request == null
                || request.version() == null
                || request.version() < 0
                || (!request.remarkPresent() && !request.reminderAtPresent())) {
            throw WorkspaceException.validation();
        }
    }

    private String normalizeRemark(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim();
        if (codePoints(normalized) > 500) {
            throw WorkspaceException.validation();
        }
        return normalized;
    }

    private String normalizeContent(String value) {
        if (value == null) {
            throw WorkspaceException.validation();
        }
        String normalized = value.trim();
        int count = codePoints(normalized);
        if (count < 1 || count > 2000) {
            throw WorkspaceException.validation();
        }
        return normalized;
    }

    private String normalizeOutcomeFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!OUTCOMES.contains(normalized)) {
            throw WorkspaceException.validation();
        }
        return normalized;
    }

    private String normalizeKeyword(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        int count = codePoints(normalized);
        if (count < 1 || count > 100) {
            throw WorkspaceException.validation();
        }
        return normalized
                .replace("=", "==")
                .replace("%", "=%")
                .replace("_", "=_");
    }

    private boolean outcomeAllowed(String status, String outcome) {
        if (!STATUSES.contains(status)) {
            return false;
        }
        return switch (outcome) {
            case "ONBOARDED" -> "OFFER".equals(status);
            case "COMPANY_REJECTED" -> "REJECTED".equals(status);
            case "APPLICANT_DECLINED" -> "WITHDRAWN".equals(status);
            case "NO_OFFER" -> "REJECTED".equals(status) || "WITHDRAWN".equals(status);
            default -> false;
        };
    }

    private int codePoints(String value) {
        return value.codePointCount(0, value.length());
    }
}
