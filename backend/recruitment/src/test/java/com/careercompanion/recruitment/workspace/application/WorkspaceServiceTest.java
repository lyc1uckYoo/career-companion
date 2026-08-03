package com.careercompanion.recruitment.workspace.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.workspace.persistence.WorkspaceMapper;
import com.careercompanion.recruitment.workspace.web.NoteRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkspaceServiceTest {

    private WorkspaceMapper mapper;
    private WorkspaceService service;

    @BeforeEach
    void setUp() {
        mapper = mock(WorkspaceMapper.class);
        service = new WorkspaceService(mapper);
    }

    @Test
    void trendFillsEveryMissingShanghaiCalendarDay() {
        LocalDate begin = LocalDate.of(2026, 7, 26);
        LocalDate end = LocalDate.of(2026, 7, 28);
        when(mapper.findTrend(
                org.mockito.ArgumentMatchers.eq(1011L),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        )).thenReturn(List.of(new WorkspaceMapper.TrendRow(end, 2L)));

        assertThat(service.trend(1011L, begin, end))
                .extracting(WorkspaceViews.TrendPoint::date, WorkspaceViews.TrendPoint::count)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(begin, 0L),
                        org.assertj.core.groups.Tuple.tuple(begin.plusDays(1), 0L),
                        org.assertj.core.groups.Tuple.tuple(end, 2L)
                );
    }

    @Test
    void noteUpdateRejectsAStaleVersionBeforeWriting() {
        when(mapper.findOwnedForUpdate(1011L, 41001L))
                .thenReturn(workspaceRow());
        when(mapper.findOwnedNote(1011L, 41001L, 43001L))
                .thenReturn(new WorkspaceMapper.OwnedNoteRow(
                        43001L,
                        41001L,
                        "original",
                        2,
                        Instant.parse("2026-07-28T07:00:00Z"),
                        Instant.parse("2026-07-28T07:00:00Z")
                ));

        assertThatThrownBy(() -> service.updateNote(
                1011L,
                41001L,
                43001L,
                new NoteRequest("updated", 1)
        )).isInstanceOfSatisfying(ApiException.class, exception ->
                assertThat(exception.code())
                        .isEqualTo("APPLICATION_NOTE_VERSION_CONFLICT"));

        verify(mapper, never()).updateNote(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt()
        );
    }

    private WorkspaceMapper.WorkspaceRow workspaceRow() {
        return new WorkspaceMapper.WorkspaceRow(
                41001L,
                "SUBMITTED",
                39001L,
                "Java Engineer",
                25001L,
                "Example Company",
                null,
                null,
                null,
                null,
                1
        );
    }
}
