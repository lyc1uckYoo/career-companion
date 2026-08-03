package com.careercompanion.recruitment.notification.admin.application;

import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementEventWrite;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementInsert;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementRow;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementStateRow;
import com.careercompanion.recruitment.notification.domain.AnnouncementAudienceType;
import com.careercompanion.recruitment.notification.domain.AnnouncementContent;
import com.careercompanion.recruitment.notification.domain.AnnouncementStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminAnnouncementServiceTest {

    private static final long ANNOUNCEMENT_ID = 7001L;
    private static final long ADMIN_ID = 3001L;
    private static final Instant NOW = Instant.parse("2026-07-28T05:00:00Z");

    private final AdminAnnouncementMapper mapper =
            mock(AdminAnnouncementMapper.class);
    private final AdminAnnouncementService service =
            new AdminAnnouncementService(
                    mapper,
                    Clock.fixed(NOW, ZoneOffset.UTC)
            );

    @Test
    void parsesFiltersEscapesKeywordAndRejectsBlankKeyword() {
        AdminAnnouncementQuery query = AdminAnnouncementQuery.parse(
                "2",
                "10",
                "published",
                "user_all",
                " 100%_= "
        );

        assertThat(query.offset()).isEqualTo(10);
        assertThat(query.status()).isEqualTo(AnnouncementStatus.PUBLISHED);
        assertThat(query.audienceType())
                .isEqualTo(AnnouncementAudienceType.USER_ALL);
        assertThat(query.keyword()).isEqualTo("100=%=_==");

        assertThatThrownBy(() -> AdminAnnouncementQuery.parse(
                "1",
                "20",
                null,
                null,
                " "
        )).isInstanceOf(AdminAnnouncementException.class)
                .extracting("code")
                .isEqualTo("ANNOUNCEMENT_VALIDATION_FAILED");
    }

    @Test
    void createsDraftAndImmutableCreateEventWithGeneratedId() {
        AnnouncementContent content = content(AnnouncementAudienceType.ALL);
        doAnswer(invocation -> {
            AnnouncementInsert insert = invocation.getArgument(0);
            insert.setId(ANNOUNCEMENT_ID);
            return 1;
        }).when(mapper).insertAnnouncement(any(AnnouncementInsert.class));
        when(mapper.insertEvent(any(AnnouncementEventWrite.class)))
                .thenReturn(1);
        when(mapper.findById(ANNOUNCEMENT_ID)).thenReturn(row(
                AnnouncementStatus.DRAFT,
                0,
                0
        ));
        when(mapper.findEvents(ANNOUNCEMENT_ID)).thenReturn(List.of());

        AdminAnnouncementViews.Detail detail = service.create(
                ADMIN_ID,
                new AdminAnnouncementCommands.Create(content),
                "trace-create"
        );

        assertThat(detail.id()).isEqualTo(ANNOUNCEMENT_ID);
        assertThat(detail.status()).isEqualTo(AnnouncementStatus.DRAFT);
        assertThat(detail.createdAt())
                .isEqualTo("2026-07-28T12:00:00.000+08:00");
        ArgumentCaptor<AnnouncementEventWrite> event =
                ArgumentCaptor.forClass(AnnouncementEventWrite.class);
        verify(mapper).insertEvent(event.capture());
        assertThat(event.getValue().announcementId())
                .isEqualTo(ANNOUNCEMENT_ID);
        assertThat(event.getValue().beforeVersion()).isNull();
        assertThat(event.getValue().afterVersion()).isZero();
        assertThat(event.getValue().actorId()).isEqualTo(ADMIN_ID);
    }

    @Test
    void publishesFullSnapshotAndUsesPublishedVersionForFanout() {
        String supplementary = new String(Character.toChars(0x1F680));
        String fullContent = supplementary.repeat(2000);
        AnnouncementStateRow draft = stateRow(
                AnnouncementStatus.DRAFT,
                4,
                AnnouncementAudienceType.ALL,
                null,
                fullContent,
                null,
                null
        );
        when(mapper.findByIdForUpdate(ANNOUNCEMENT_ID)).thenReturn(draft);
        when(mapper.publish(ANNOUNCEMENT_ID, 4, 5, NOW)).thenReturn(1);
        when(mapper.insertEvent(any(AnnouncementEventWrite.class)))
                .thenReturn(1);
        when(mapper.fanout(
                ANNOUNCEMENT_ID,
                5,
                AnnouncementAudienceType.ALL,
                null,
                "系统公告",
                fullContent,
                NOW
        )).thenReturn(3);
        when(mapper.findById(ANNOUNCEMENT_ID)).thenReturn(row(
                AnnouncementStatus.PUBLISHED,
                5,
                3,
                fullContent,
                NOW,
                null
        ));
        when(mapper.findEvents(ANNOUNCEMENT_ID)).thenReturn(List.of());

        AdminAnnouncementViews.Detail detail = service.publish(
                ADMIN_ID,
                ANNOUNCEMENT_ID,
                new AdminAnnouncementCommands.Publish(4),
                "trace-publish"
        );

        assertThat(detail.content()).isEqualTo(fullContent);
        assertThat(detail.content().codePointCount(
                0,
                detail.content().length()
        )).isEqualTo(2000);
        assertThat(detail.recipientCount()).isEqualTo(3);
        verify(mapper).fanout(
                ANNOUNCEMENT_ID,
                5,
                AnnouncementAudienceType.ALL,
                null,
                "系统公告",
                fullContent,
                NOW
        );
    }

    @Test
    void targetedPublishRequiresExactlyOneEligibleRecipient() {
        AnnouncementStateRow draft = stateRow(
                AnnouncementStatus.DRAFT,
                0,
                AnnouncementAudienceType.USER_ONE,
                1009L,
                "正文内容",
                null,
                null
        );
        when(mapper.findByIdForUpdate(ANNOUNCEMENT_ID)).thenReturn(draft);
        when(mapper.publish(ANNOUNCEMENT_ID, 0, 1, NOW)).thenReturn(1);
        when(mapper.insertEvent(any(AnnouncementEventWrite.class)))
                .thenReturn(1);
        when(mapper.fanout(
                eq(ANNOUNCEMENT_ID),
                eq(1L),
                eq(AnnouncementAudienceType.USER_ONE),
                eq(1009L),
                eq("系统公告"),
                eq("正文内容"),
                eq(NOW)
        )).thenReturn(0);

        assertThatThrownBy(() -> service.publish(
                ADMIN_ID,
                ANNOUNCEMENT_ID,
                new AdminAnnouncementCommands.Publish(0),
                "trace-target"
        )).isInstanceOf(AdminAnnouncementException.class)
                .extracting("code")
                .isEqualTo("ANNOUNCEMENT_TARGET_NOT_FOUND");
    }

    @Test
    void withdrawsNotificationsByPublishVersionNotWithdrawnRootVersion() {
        AnnouncementStateRow published = stateRow(
                AnnouncementStatus.PUBLISHED,
                5,
                AnnouncementAudienceType.USER_ALL,
                null,
                "正文内容",
                NOW.minusSeconds(60),
                null
        );
        when(mapper.findByIdForUpdate(ANNOUNCEMENT_ID))
                .thenReturn(published);
        when(mapper.withdraw(ANNOUNCEMENT_ID, 5, 6, NOW)).thenReturn(1);
        when(mapper.insertEvent(any(AnnouncementEventWrite.class)))
                .thenReturn(1);
        when(mapper.findById(ANNOUNCEMENT_ID)).thenReturn(row(
                AnnouncementStatus.WITHDRAWN,
                6,
                2,
                "正文内容",
                NOW.minusSeconds(60),
                NOW
        ));
        when(mapper.findEvents(ANNOUNCEMENT_ID)).thenReturn(List.of());

        service.withdraw(
                ADMIN_ID,
                ANNOUNCEMENT_ID,
                new AdminAnnouncementCommands.Withdraw(5, " 内容已过期 "),
                "trace-withdraw"
        );

        verify(mapper).withdrawNotifications(
                ANNOUNCEMENT_ID,
                5,
                NOW
        );
    }

    @Test
    void softDeletesOnlyMatchingDraft() {
        when(mapper.findByIdForUpdate(ANNOUNCEMENT_ID)).thenReturn(stateRow(
                AnnouncementStatus.DRAFT, 3, AnnouncementAudienceType.ALL,
                null, "draft", null, null));
        when(mapper.deleteDraft(ANNOUNCEMENT_ID, 3, ADMIN_ID, NOW))
                .thenReturn(1);

        service.deleteDraft(
                ADMIN_ID, ANNOUNCEMENT_ID, 3, "trace-delete");

        verify(mapper).deleteDraft(ANNOUNCEMENT_ID, 3, ADMIN_ID, NOW);
    }

    @Test
    void rejectsDeletingPublishedAnnouncement() {
        when(mapper.findByIdForUpdate(ANNOUNCEMENT_ID)).thenReturn(stateRow(
                AnnouncementStatus.PUBLISHED, 3,
                AnnouncementAudienceType.ALL, null, "published",
                NOW.minusSeconds(60), null));

        assertThatThrownBy(() -> service.deleteDraft(
                ADMIN_ID, ANNOUNCEMENT_ID, 3, "trace-delete"))
                .isInstanceOf(AdminAnnouncementException.class)
                .extracting("code")
                .isEqualTo("ANNOUNCEMENT_STATE_CONFLICT");
    }

    private AnnouncementContent content(
            AnnouncementAudienceType audienceType
    ) {
        return new AnnouncementContent(
                "系统公告",
                "正文内容",
                audienceType,
                null
        );
    }

    private AnnouncementStateRow stateRow(
            AnnouncementStatus status,
            long version,
            AnnouncementAudienceType audienceType,
            Long targetPrincipalId,
            String body,
            Instant publishedAt,
            Instant withdrawnAt
    ) {
        return new AnnouncementStateRow(
                ANNOUNCEMENT_ID,
                "系统公告",
                body,
                audienceType,
                targetPrincipalId,
                status,
                version,
                ADMIN_ID,
                NOW.minusSeconds(3600),
                status == AnnouncementStatus.DRAFT
                        ? NOW.minusSeconds(60)
                        : publishedAt,
                publishedAt,
                withdrawnAt
        );
    }

    private AnnouncementRow row(
            AnnouncementStatus status,
            long version,
            long recipientCount
    ) {
        return row(
                status,
                version,
                recipientCount,
                "正文内容",
                status == AnnouncementStatus.PUBLISHED ? NOW : null,
                status == AnnouncementStatus.WITHDRAWN ? NOW : null
        );
    }

    private AnnouncementRow row(
            AnnouncementStatus status,
            long version,
            long recipientCount,
            String body,
            Instant publishedAt,
            Instant withdrawnAt
    ) {
        return new AnnouncementRow(
                ANNOUNCEMENT_ID,
                "系统公告",
                body,
                AnnouncementAudienceType.ALL,
                null,
                status,
                version,
                ADMIN_ID,
                recipientCount,
                NOW.minusSeconds(3600),
                NOW,
                publishedAt,
                withdrawnAt
        );
    }
}
