package com.careercompanion.recruitment.notification.admin.application;

import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementEventRow;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementEventWrite;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementInsert;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementRow;
import com.careercompanion.recruitment.notification.admin.persistence.AdminAnnouncementMapper.AnnouncementStateRow;
import com.careercompanion.recruitment.notification.application.NotificationService;
import com.careercompanion.recruitment.notification.domain.AnnouncementActorType;
import com.careercompanion.recruitment.notification.domain.AnnouncementContent;
import com.careercompanion.recruitment.notification.domain.AnnouncementRuleException;
import com.careercompanion.recruitment.notification.domain.AnnouncementState;
import com.careercompanion.recruitment.notification.domain.AnnouncementStateMachine;
import com.careercompanion.recruitment.notification.domain.AnnouncementTransition;
import com.careercompanion.recruitment.notification.domain.AnnouncementViolation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

@Service
@Profile("identity")
public class AdminAnnouncementService {

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");

    private final AdminAnnouncementMapper mapper;
    private final Clock clock;

    @Autowired
    public AdminAnnouncementService(AdminAnnouncementMapper mapper) {
        this(mapper, Clock.systemUTC());
    }

    AdminAnnouncementService(
            AdminAnnouncementMapper mapper,
            Clock clock
    ) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AdminAnnouncementViews.Page list(AdminAnnouncementQuery query) {
        Objects.requireNonNull(query, "query");
        long total = mapper.count(query);
        List<AdminAnnouncementViews.Summary> items =
                query.offset() >= total
                        ? List.of()
                        : mapper.findPage(query).stream()
                                .map(this::summary)
                                .toList();
        return new AdminAnnouncementViews.Page(
                items,
                query.page(),
                query.size(),
                total
        );
    }

    @Transactional(readOnly = true)
    public AdminAnnouncementViews.Detail get(long announcementId) {
        requireAnnouncementId(announcementId);
        return detail(requireAnnouncement(mapper.findById(announcementId)));
    }

    @Transactional
    public AdminAnnouncementViews.Detail create(
            long actorId,
            AdminAnnouncementCommands.Create command,
            String traceId
    ) {
        requireContext(actorId, traceId);
        Objects.requireNonNull(command, "command");
        AnnouncementTransition transition = translate(() ->
                AnnouncementStateMachine.create(
                        command.content(),
                        AnnouncementActorType.ADMIN,
                        clock.instant()
                )
        );
        AnnouncementState after = transition.after();
        AnnouncementInsert insert = new AnnouncementInsert(
                after.content().title(),
                after.content().content(),
                after.content().audienceType(),
                after.content().targetPrincipalId(),
                after.status(),
                after.version(),
                actorId,
                after.createdAt(),
                after.updatedAt(),
                after.publishedAt(),
                after.withdrawnAt()
        );
        requireOne(
                mapper.insertAnnouncement(insert),
                "Announcement insert did not affect one row"
        );
        if (insert.getId() == null || insert.getId() <= 0) {
            throw new IllegalStateException(
                    "Announcement generated id is unavailable"
            );
        }
        insertEvent(insert.getId(), actorId, traceId, transition);
        return detail(requireAnnouncement(mapper.findById(insert.getId())));
    }

    @Transactional
    public AdminAnnouncementViews.Detail update(
            long actorId,
            long announcementId,
            AdminAnnouncementCommands.Update command,
            String traceId
    ) {
        requireContext(actorId, traceId);
        requireAnnouncementId(announcementId);
        Objects.requireNonNull(command, "command");
        AnnouncementStateRow current =
                requireState(mapper.findByIdForUpdate(announcementId));
        AnnouncementTransition transition = translate(() ->
                AnnouncementStateMachine.update(
                        toState(current),
                        command.version(),
                        command.content(),
                        AnnouncementActorType.ADMIN,
                        clock.instant()
                )
        );
        AnnouncementState after = transition.after();
        if (mapper.updateDraft(
                announcementId,
                command.version(),
                after.version(),
                after.content().title(),
                after.content().content(),
                after.content().audienceType(),
                after.content().targetPrincipalId(),
                after.updatedAt()
        ) != 1) {
            throw translateRace(announcementId, command.version());
        }
        insertEvent(announcementId, actorId, traceId, transition);
        return detail(requireAnnouncement(mapper.findById(announcementId)));
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public AdminAnnouncementViews.Detail publish(
            long actorId,
            long announcementId,
            AdminAnnouncementCommands.Publish command,
            String traceId
    ) {
        requireContext(actorId, traceId);
        requireAnnouncementId(announcementId);
        Objects.requireNonNull(command, "command");
        AnnouncementStateRow current =
                requireState(mapper.findByIdForUpdate(announcementId));
        AnnouncementTransition transition = translate(() ->
                AnnouncementStateMachine.publish(
                        toState(current),
                        command.version(),
                        AnnouncementActorType.ADMIN,
                        clock.instant()
                )
        );
        AnnouncementState after = transition.after();
        if (mapper.publish(
                announcementId,
                command.version(),
                after.version(),
                after.publishedAt()
        ) != 1) {
            throw translateRace(announcementId, command.version());
        }
        insertEvent(announcementId, actorId, traceId, transition);
        int recipients = mapper.fanout(
                announcementId,
                after.version(),
                after.content().audienceType(),
                after.content().targetPrincipalId(),
                after.content().title(),
                after.content().content(),
                after.publishedAt()
        );
        if (after.content().audienceType().targeted()
                && recipients != 1) {
            throw AdminAnnouncementException.targetNotFound();
        }
        return detail(requireAnnouncement(mapper.findById(announcementId)));
    }

    @Transactional
    public AdminAnnouncementViews.Detail withdraw(
            long actorId,
            long announcementId,
            AdminAnnouncementCommands.Withdraw command,
            String traceId
    ) {
        requireContext(actorId, traceId);
        requireAnnouncementId(announcementId);
        Objects.requireNonNull(command, "command");
        AnnouncementStateRow current =
                requireState(mapper.findByIdForUpdate(announcementId));
        AnnouncementTransition transition = translate(() ->
                AnnouncementStateMachine.withdraw(
                        toState(current),
                        command.version(),
                        AnnouncementActorType.ADMIN,
                        command.reason(),
                        clock.instant()
                )
        );
        AnnouncementState after = transition.after();
        if (mapper.withdraw(
                announcementId,
                command.version(),
                after.version(),
                after.withdrawnAt()
        ) != 1) {
            throw translateRace(announcementId, command.version());
        }
        insertEvent(announcementId, actorId, traceId, transition);
        mapper.withdrawNotifications(
                announcementId,
                transition.before().version(),
                after.withdrawnAt()
        );
        return detail(requireAnnouncement(mapper.findById(announcementId)));
    }

    @Transactional
    public void deleteDraft(long actorId, long announcementId,
                            long expectedVersion, String traceId) {
        requireContext(actorId, traceId);
        requireAnnouncementId(announcementId);
        AnnouncementStateRow current =
                requireState(mapper.findByIdForUpdate(announcementId));
        if (current.version() != expectedVersion) {
            throw AdminAnnouncementException.versionConflict();
        }
        if (current.status()
                != com.careercompanion.recruitment.notification.domain
                .AnnouncementStatus.DRAFT) {
            throw AdminAnnouncementException.stateConflict();
        }
        if (mapper.deleteDraft(announcementId, expectedVersion,
                actorId, clock.instant()) != 1) {
            throw translateRace(announcementId, expectedVersion);
        }
    }

    private void insertEvent(
            long announcementId,
            long actorId,
            String traceId,
            AnnouncementTransition transition
    ) {
        AnnouncementState before = transition.before();
        AnnouncementState after = transition.after();
        requireOne(
                mapper.insertEvent(new AnnouncementEventWrite(
                        announcementId,
                        transition.action(),
                        before == null ? null : before.status(),
                        after.status(),
                        before == null ? null : before.version(),
                        after.version(),
                        transition.contentHash(),
                        after.content().audienceType(),
                        after.content().targetPrincipalId(),
                        transition.actorType(),
                        actorId,
                        transition.reason(),
                        after.updatedAt(),
                        traceId
                )),
                "Announcement event insert did not affect one row"
        );
    }

    private AdminAnnouncementViews.Detail detail(AnnouncementRow row) {
        return new AdminAnnouncementViews.Detail(
                row.id(),
                row.title(),
                row.content(),
                row.audienceType(),
                row.targetPrincipalId(),
                row.status(),
                row.version(),
                row.createdBy(),
                row.recipientCount(),
                format(row.createdAt()),
                format(row.updatedAt()),
                format(row.publishedAt()),
                format(row.withdrawnAt()),
                mapper.findEvents(row.id()).stream()
                        .map(this::event)
                        .toList()
        );
    }

    private AdminAnnouncementViews.Summary summary(AnnouncementRow row) {
        return new AdminAnnouncementViews.Summary(
                row.id(),
                row.title(),
                NotificationService.excerpt(row.content()),
                row.audienceType(),
                row.targetPrincipalId(),
                row.status(),
                row.version(),
                row.createdBy(),
                row.recipientCount(),
                format(row.createdAt()),
                format(row.updatedAt()),
                format(row.publishedAt()),
                format(row.withdrawnAt())
        );
    }

    private AdminAnnouncementViews.Event event(AnnouncementEventRow row) {
        return new AdminAnnouncementViews.Event(
                row.id(),
                row.action(),
                row.beforeStatus(),
                row.afterStatus(),
                row.beforeVersion(),
                row.afterVersion(),
                row.contentHash(),
                row.audienceType(),
                row.targetPrincipalId(),
                row.actorType(),
                row.actorId(),
                row.reason(),
                format(row.occurredAt()),
                row.traceId()
        );
    }

    private AnnouncementState toState(AnnouncementStateRow row) {
        return translate(() -> new AnnouncementState(
                row.status(),
                row.version(),
                new AnnouncementContent(
                        row.title(),
                        row.content(),
                        row.audienceType(),
                        row.targetPrincipalId()
                ),
                row.createdAt(),
                row.updatedAt(),
                row.publishedAt(),
                row.withdrawnAt()
        ));
    }

    private AdminAnnouncementException translateRace(
            long announcementId,
            long expectedVersion
    ) {
        AnnouncementRow latest = mapper.findById(announcementId);
        if (latest == null) {
            return AdminAnnouncementException.notFound();
        }
        if (latest.version() != expectedVersion) {
            return AdminAnnouncementException.versionConflict();
        }
        return AdminAnnouncementException.stateConflict();
    }

    private AnnouncementRow requireAnnouncement(AnnouncementRow row) {
        if (row == null) {
            throw AdminAnnouncementException.notFound();
        }
        return row;
    }

    private AnnouncementStateRow requireState(AnnouncementStateRow row) {
        if (row == null) {
            throw AdminAnnouncementException.notFound();
        }
        return row;
    }

    private void requireAnnouncementId(long announcementId) {
        if (announcementId <= 0) {
            throw AdminAnnouncementException.validationFailed();
        }
    }

    private void requireContext(long actorId, String traceId) {
        if (actorId <= 0
                || traceId == null
                || traceId.isBlank()
                || traceId.length() > 64) {
            throw AdminAnnouncementException.validationFailed();
        }
    }

    private void requireOne(int affected, String message) {
        if (affected != 1) {
            throw new IllegalStateException(message);
        }
    }

    private String format(Instant value) {
        return value == null
                ? null
                : FORMATTER.format(value.atZone(DISPLAY_ZONE));
    }

    private <T> T translate(Supplier<T> action) {
        try {
            return action.get();
        } catch (AnnouncementRuleException exception) {
            throw translate(exception.violation());
        } catch (NullPointerException exception) {
            throw AdminAnnouncementException.validationFailed();
        }
    }

    private AdminAnnouncementException translate(
            AnnouncementViolation violation
    ) {
        return switch (violation) {
            case VERSION_CONFLICT ->
                    AdminAnnouncementException.versionConflict();
            case STATE_CONFLICT ->
                    AdminAnnouncementException.stateConflict();
            case WITHDRAW_REASON_REQUIRED ->
                    AdminAnnouncementException.withdrawReasonRequired();
            case CONTENT_INVALID, AUDIENCE_INVALID, STATE_SNAPSHOT_INVALID,
                    ACTOR_NOT_ALLOWED, OCCURRED_AT_INVALID ->
                    AdminAnnouncementException.validationFailed();
        };
    }
}
