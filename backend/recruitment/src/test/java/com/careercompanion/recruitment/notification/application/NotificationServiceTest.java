package com.careercompanion.recruitment.notification.application;

import com.careercompanion.framework.web.ApiException;
import com.careercompanion.recruitment.notification.domain.NotificationActionKind;
import com.careercompanion.recruitment.notification.domain.NotificationCategory;
import com.careercompanion.recruitment.notification.domain.NotificationRecipientType;
import com.careercompanion.recruitment.notification.domain.NotificationType;
import com.careercompanion.recruitment.notification.persistence.NotificationMapper;
import com.careercompanion.recruitment.notification.persistence.NotificationMapper.NotificationRow;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NotificationServiceTest {

    private static final Instant NOW =
            Instant.parse("2026-07-28T01:00:00Z");

    @Test
    void listsUnicodeExcerptAndFormatsShanghaiOffset() {
        NotificationMapper mapper = mock(NotificationMapper.class);
        NotificationService service = service(mapper);
        NotificationQuery query = NotificationQuery.parse(
                "1",
                "20",
                "unread",
                "interview",
                null,
                null
        );
        String content = "😀".repeat(120) + "尾";
        when(mapper.count(
                NotificationRecipientType.USER,
                1901L,
                query
        )).thenReturn(1L);
        when(mapper.findPage(
                NotificationRecipientType.USER,
                1901L,
                query
        )).thenReturn(List.of(row(content, null, null, null)));

        NotificationViews.Summary item = service.list(
                NotificationRecipientType.USER,
                1901L,
                query
        ).items().get(0);

        assertThat(item.contentExcerpt())
                .isEqualTo("😀".repeat(120) + "…");
        assertThat(item.createdAt()).isEqualTo(
                "2026-07-28T09:00:00+08:00"
        );
        assertThat(item.withdrawnAt()).isNull();
    }

    @Test
    void readArchiveAndReadAllPreserveFrozenResponseShapes() {
        NotificationMapper mapper = mock(NotificationMapper.class);
        NotificationService service = service(mapper);
        NotificationRow read = row("content", NOW, null, null);
        NotificationRow archived = row("content", NOW, NOW, null);
        when(mapper.findAccessible(
                NotificationRecipientType.USER,
                1901L,
                1L
        )).thenReturn(read, archived);
        when(mapper.markAllRead(
                NotificationRecipientType.USER,
                1901L,
                NOW
        )).thenReturn(0);

        assertThat(service.read(
                NotificationRecipientType.USER,
                1901L,
                1L
        ).readAt()).isEqualTo("2026-07-28T09:00:00+08:00");
        assertThat(service.archive(
                NotificationRecipientType.USER,
                1901L,
                1L
        ).archivedAt()).isEqualTo("2026-07-28T09:00:00+08:00");
        assertThat(service.readAll(
                NotificationRecipientType.USER,
                1901L
        ).updatedCount()).isZero();
    }

    @Test
    void withdrawnOrForeignIdIsNotFound() {
        NotificationMapper mapper = mock(NotificationMapper.class);
        NotificationService service = service(mapper);

        assertThatThrownBy(() -> service.get(
                NotificationRecipientType.ENTERPRISE,
                2911L,
                999L
        )).isInstanceOf(ApiException.class)
                .extracting(throwable -> ((ApiException) throwable).code())
                .isEqualTo("NOTIFICATION_NOT_FOUND");
    }

    private NotificationService service(NotificationMapper mapper) {
        return new NotificationService(
                mapper,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    private NotificationRow row(
            String content,
            Instant readAt,
            Instant archivedAt,
            Instant withdrawnAt
    ) {
        return new NotificationRow(
                1L,
                NotificationCategory.INTERVIEW,
                NotificationType.INTERVIEW_SCHEDULED,
                "面试已安排",
                content,
                NotificationActionKind.INTERVIEW_DETAIL,
                5901L,
                readAt,
                archivedAt,
                withdrawnAt,
                NOW
        );
    }
}
