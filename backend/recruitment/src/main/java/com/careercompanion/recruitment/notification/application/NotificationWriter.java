package com.careercompanion.recruitment.notification.application;

import com.careercompanion.recruitment.application.domain.ApplicationAction;
import com.careercompanion.recruitment.interview.domain.InterviewAction;
import com.careercompanion.recruitment.notification.domain.NotificationActionKind;
import com.careercompanion.recruitment.notification.domain.NotificationCategory;
import com.careercompanion.recruitment.notification.domain.NotificationDedupeKey;
import com.careercompanion.recruitment.notification.domain.NotificationRecipientType;
import com.careercompanion.recruitment.notification.domain.NotificationSourceType;
import com.careercompanion.recruitment.notification.domain.NotificationType;
import com.careercompanion.recruitment.notification.persistence.NotificationMapper;
import com.careercompanion.recruitment.notification.persistence.NotificationMapper.NotificationWrite;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@Profile("identity")
public class NotificationWriter {

    private final NotificationMapper mapper;

    public NotificationWriter(NotificationMapper mapper) {
        this.mapper = mapper;
    }

    public void application(
            ApplicationAction action,
            long eventId,
            long sourceVersion,
            long applicationId,
            long applicantId,
            long companyId,
            String jobTitle,
            Instant occurredAt
    ) {
        NotificationType type = switch (action) {
            case SUBMIT -> NotificationType.NEW_APPLICATION;
            case START_SCREENING ->
                    NotificationType.APPLICATION_SCREENING;
            case ENTER_INTERVIEW ->
                    NotificationType.APPLICATION_INTERVIEW_STAGE;
            case MAKE_OFFER -> NotificationType.APPLICATION_OFFER;
            case REJECT -> NotificationType.APPLICATION_REJECTED;
            case WITHDRAW -> NotificationType.APPLICATION_WITHDRAWN;
        };
        NotificationRecipientType recipientType =
                action == ApplicationAction.SUBMIT
                        || action == ApplicationAction.WITHDRAW
                        ? NotificationRecipientType.ENTERPRISE
                        : NotificationRecipientType.USER;
        long recipientId = recipientType == NotificationRecipientType.USER
                ? applicantId
                : enterpriseRecipient(companyId);
        String title = switch (type) {
            case NEW_APPLICATION -> "收到新投递";
            case APPLICATION_SCREENING -> "投递进入筛选";
            case APPLICATION_INTERVIEW_STAGE -> "投递进入面试阶段";
            case APPLICATION_OFFER -> "收到 Offer";
            case APPLICATION_REJECTED -> "投递结果更新";
            case APPLICATION_WITHDRAWN -> "候选人撤回投递";
            default -> throw new IllegalStateException(
                    "Unsupported application notification type"
            );
        };
        String content = switch (type) {
            case NEW_APPLICATION -> "收到一份“" + jobTitle + "”的新投递。";
            case APPLICATION_SCREENING ->
                    "你对“" + jobTitle + "”的投递已进入筛选。";
            case APPLICATION_INTERVIEW_STAGE ->
                    "你对“" + jobTitle + "”的投递已进入面试阶段。";
            case APPLICATION_OFFER ->
                    "你对“" + jobTitle + "”的投递已进入 Offer 阶段。";
            case APPLICATION_REJECTED ->
                    "你对“" + jobTitle + "”的投递结果已更新。";
            case APPLICATION_WITHDRAWN ->
                    "候选人已撤回“" + jobTitle + "”的投递。";
            default -> throw new IllegalStateException(
                    "Unsupported application notification type"
            );
        };
        write(
                recipientType,
                recipientId,
                NotificationCategory.APPLICATION,
                type,
                NotificationSourceType.APPLICATION_EVENT,
                eventId,
                sourceVersion,
                title,
                content,
                NotificationActionKind.APPLICATION_DETAIL,
                applicationId,
                occurredAt
        );
    }

    public void interview(
            InterviewAction action,
            long eventId,
            long sourceVersion,
            long interviewId,
            long applicantId,
            long companyId,
            String jobTitle,
            boolean autoCancelForEnterprise,
            Instant occurredAt
    ) {
        NotificationType type = switch (action) {
            case SCHEDULE -> NotificationType.INTERVIEW_SCHEDULED;
            case RESCHEDULE -> NotificationType.INTERVIEW_RESCHEDULED;
            case CONFIRM -> NotificationType.INTERVIEW_CONFIRMED;
            case DECLINE -> NotificationType.INTERVIEW_DECLINED;
            case COMPLETE -> NotificationType.INTERVIEW_COMPLETED;
            case CANCEL -> NotificationType.INTERVIEW_CANCELLED;
            case MARK_NO_SHOW -> NotificationType.INTERVIEW_NO_SHOW;
            case AUTO_CANCEL ->
                    NotificationType.INTERVIEW_AUTO_CANCELLED;
        };
        boolean enterpriseRecipient = action == InterviewAction.CONFIRM
                || action == InterviewAction.DECLINE
                || (action == InterviewAction.AUTO_CANCEL
                && autoCancelForEnterprise);
        NotificationRecipientType recipientType = enterpriseRecipient
                ? NotificationRecipientType.ENTERPRISE
                : NotificationRecipientType.USER;
        long recipientId = enterpriseRecipient
                ? enterpriseRecipient(companyId)
                : applicantId;
        String title = switch (type) {
            case INTERVIEW_SCHEDULED -> "面试已安排";
            case INTERVIEW_RESCHEDULED -> "面试已改期";
            case INTERVIEW_CONFIRMED -> "候选人已确认面试";
            case INTERVIEW_DECLINED -> "候选人已拒绝面试";
            case INTERVIEW_COMPLETED -> "面试已完成";
            case INTERVIEW_CANCELLED -> "面试已取消";
            case INTERVIEW_NO_SHOW -> "面试已标记缺席";
            case INTERVIEW_AUTO_CANCELLED -> "面试排期已自动取消";
            default -> throw new IllegalStateException(
                    "Unsupported interview notification type"
            );
        };
        String content = switch (type) {
            case INTERVIEW_SCHEDULED ->
                    "“" + jobTitle + "”的面试已安排，请查看详情。";
            case INTERVIEW_RESCHEDULED ->
                    "“" + jobTitle + "”的面试时间已更新，请查看详情。";
            case INTERVIEW_CONFIRMED ->
                    "候选人已确认“" + jobTitle + "”的面试。";
            case INTERVIEW_DECLINED ->
                    "候选人已拒绝“" + jobTitle + "”的面试。";
            case INTERVIEW_COMPLETED ->
                    "“" + jobTitle + "”的面试已完成。";
            case INTERVIEW_CANCELLED ->
                    "“" + jobTitle + "”的面试已取消，请查看详情。";
            case INTERVIEW_NO_SHOW ->
                    "“" + jobTitle + "”的面试已标记缺席。";
            case INTERVIEW_AUTO_CANCELLED ->
                    "因投递状态变化，“" + jobTitle + "”的面试已自动取消。";
            default -> throw new IllegalStateException(
                    "Unsupported interview notification type"
            );
        };
        write(
                recipientType,
                recipientId,
                NotificationCategory.INTERVIEW,
                type,
                NotificationSourceType.INTERVIEW_EVENT,
                eventId,
                sourceVersion,
                title,
                content,
                NotificationActionKind.INTERVIEW_DETAIL,
                interviewId,
                occurredAt
        );
    }

    public void community(
            NotificationType type,
            long sourceId,
            long sourceVersion,
            long recipientId,
            String actorName,
            String postTitle,
            Long postId,
            Instant occurredAt
    ) {
        if (type != NotificationType.COMMUNITY_POST_LIKED
                && type != NotificationType.COMMUNITY_POST_COMMENTED
                && type != NotificationType.COMMUNITY_USER_FOLLOWED) {
            throw new IllegalArgumentException("Unsupported community notification type");
        }
        String title = switch (type) {
            case COMMUNITY_POST_LIKED -> "帖子收到新点赞";
            case COMMUNITY_POST_COMMENTED -> "帖子收到新评论";
            case COMMUNITY_USER_FOLLOWED -> "收到新关注";
            default -> throw new IllegalStateException("Unsupported community notification type");
        };
        String content = switch (type) {
            case COMMUNITY_POST_LIKED ->
                    actorName + " 点赞了你的帖子“" + postTitle + "”。";
            case COMMUNITY_POST_COMMENTED ->
                    actorName + " 评论了你的帖子“" + postTitle + "”。";
            case COMMUNITY_USER_FOLLOWED ->
                    actorName + " 关注了你。";
            default -> throw new IllegalStateException("Unsupported community notification type");
        };
        write(
                NotificationRecipientType.USER,
                recipientId,
                NotificationCategory.COMMUNITY,
                type,
                NotificationSourceType.COMMUNITY_INTERACTION,
                sourceId,
                sourceVersion,
                title,
                content,
                postId == null
                        ? NotificationActionKind.NONE
                        : NotificationActionKind.COMMUNITY_POST,
                postId,
                occurredAt
        );
    }

    private long enterpriseRecipient(long companyId) {
        Long recipient = mapper.findEnterpriseRecipient(companyId);
        if (recipient == null || recipient <= 0) {
            throw new IllegalStateException(
                    "Company has no unique enterprise account"
            );
        }
        return recipient;
    }

    private void write(
            NotificationRecipientType recipientType,
            long recipientId,
            NotificationCategory category,
            NotificationType type,
            NotificationSourceType sourceType,
            long sourceId,
            long sourceVersion,
            String title,
            String content,
            NotificationActionKind actionKind,
            Long actionResourceId,
            Instant occurredAt
    ) {
        NotificationDedupeKey dedupe = NotificationDedupeKey.create(
                recipientType,
                recipientId,
                type,
                sourceType,
                sourceId,
                sourceVersion
        );
        NotificationWrite row = new NotificationWrite(
                recipientType,
                recipientId,
                category,
                type,
                sourceType,
                sourceId,
                sourceVersion,
                dedupe.sha256(),
                title,
                content,
                actionKind,
                actionResourceId,
                occurredAt
        );
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("Notification was not inserted");
        }
    }
}
