package com.careercompanion.recruitment.notification.application;

import com.careercompanion.framework.auth.AuthorizationException;
import com.careercompanion.recruitment.notification.domain.NotificationRecipientType;
import com.careercompanion.recruitment.notification.persistence.NotificationMapper;
import com.careercompanion.recruitment.notification.persistence.NotificationMapper.NotificationRow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Service
@Profile("identity")
public class NotificationService {

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final NotificationMapper mapper;
    private final Clock clock;

    @Autowired
    public NotificationService(NotificationMapper mapper) {
        this(mapper, Clock.systemUTC());
    }

    NotificationService(NotificationMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public NotificationViews.Page list(
            NotificationRecipientType recipientType,
            long recipientId,
            NotificationQuery query
    ) {
        requireRecipient(recipientType, recipientId);
        Objects.requireNonNull(query, "query");
        long total = mapper.count(recipientType, recipientId, query);
        List<NotificationViews.Summary> items = query.offset() >= total
                ? List.of()
                : mapper.findPage(recipientType, recipientId, query).stream()
                        .map(this::summary)
                        .toList();
        return new NotificationViews.Page(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public NotificationViews.UnreadCount unreadCount(
            NotificationRecipientType recipientType,
            long recipientId
    ) {
        requireRecipient(recipientType, recipientId);
        return new NotificationViews.UnreadCount(
                mapper.countUnread(recipientType, recipientId)
        );
    }

    @Transactional(readOnly = true)
    public NotificationViews.Detail get(
            NotificationRecipientType recipientType,
            long recipientId,
            long notificationId
    ) {
        requireRecipient(recipientType, recipientId);
        requireNotificationId(notificationId);
        return detail(requireAccessible(
                recipientType,
                recipientId,
                notificationId
        ));
    }

    @Transactional
    public NotificationViews.Detail read(
            NotificationRecipientType recipientType,
            long recipientId,
            long notificationId
    ) {
        requireRecipient(recipientType, recipientId);
        requireNotificationId(notificationId);
        mapper.markRead(
                recipientType,
                recipientId,
                notificationId,
                now()
        );
        return detail(requireAccessible(
                recipientType,
                recipientId,
                notificationId
        ));
    }

    @Transactional
    public NotificationViews.ReadAllResult readAll(
            NotificationRecipientType recipientType,
            long recipientId
    ) {
        requireRecipient(recipientType, recipientId);
        return new NotificationViews.ReadAllResult(
                mapper.markAllRead(recipientType, recipientId, now())
        );
    }

    @Transactional
    public NotificationViews.Detail archive(
            NotificationRecipientType recipientType,
            long recipientId,
            long notificationId
    ) {
        requireRecipient(recipientType, recipientId);
        requireNotificationId(notificationId);
        mapper.archive(
                recipientType,
                recipientId,
                notificationId,
                now()
        );
        return detail(requireAccessible(
                recipientType,
                recipientId,
                notificationId
        ));
    }

    private NotificationRow requireAccessible(
            NotificationRecipientType recipientType,
            long recipientId,
            long notificationId
    ) {
        NotificationRow row = mapper.findAccessible(
                recipientType,
                recipientId,
                notificationId
        );
        if (row == null) {
            throw NotificationException.notFound();
        }
        return row;
    }

    private NotificationViews.Summary summary(NotificationRow row) {
        return new NotificationViews.Summary(
                row.id(),
                row.category(),
                row.type(),
                row.title(),
                excerpt(row.content()),
                row.actionKind(),
                row.actionResourceId(),
                format(row.readAt()),
                format(row.archivedAt()),
                null,
                format(row.createdAt())
        );
    }

    private NotificationViews.Detail detail(NotificationRow row) {
        return new NotificationViews.Detail(
                row.id(),
                row.category(),
                row.type(),
                row.title(),
                row.content(),
                row.actionKind(),
                row.actionResourceId(),
                format(row.readAt()),
                format(row.archivedAt()),
                null,
                format(row.createdAt())
        );
    }

    public static String excerpt(String value) {
        int codePoints = value.codePointCount(0, value.length());
        if (codePoints <= 120) {
            return value;
        }
        int end = value.offsetByCodePoints(0, 120);
        return value.substring(0, end) + "…";
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private String format(Instant value) {
        return value == null
                ? null
                : FORMATTER.format(value.atZone(DISPLAY_ZONE));
    }

    private void requireRecipient(
            NotificationRecipientType recipientType,
            long recipientId
    ) {
        if (recipientType == null || recipientId <= 0) {
            throw AuthorizationException.forbidden();
        }
    }

    private void requireNotificationId(long notificationId) {
        if (notificationId <= 0) {
            throw NotificationException.validationFailed();
        }
    }
}
