-- Local development rollback for TASK-0038.

DELETE FROM notification
WHERE category = 'COMMUNITY';

ALTER TABLE notification
    DROP CHECK chk_notification_action_resource,
    DROP CHECK chk_notification_category,
    DROP CHECK chk_notification_type_source,
    ADD CONSTRAINT chk_notification_action_resource
        CHECK ((action_kind = 'NONE' AND action_resource_id IS NULL)
            OR (action_kind IN ('APPLICATION_DETAIL', 'INTERVIEW_DETAIL')
                AND action_resource_id IS NOT NULL
                AND action_resource_id > 0)),
    ADD CONSTRAINT chk_notification_category
        CHECK (category IN ('APPLICATION', 'INTERVIEW', 'SYSTEM')),
    ADD CONSTRAINT chk_notification_type_source
        CHECK (
            (category = 'APPLICATION'
                AND type IN (
                    'NEW_APPLICATION',
                    'APPLICATION_SCREENING',
                    'APPLICATION_INTERVIEW_STAGE',
                    'APPLICATION_OFFER',
                    'APPLICATION_REJECTED',
                    'APPLICATION_WITHDRAWN'
                )
                AND source_type = 'APPLICATION_EVENT'
                AND action_kind = 'APPLICATION_DETAIL')
            OR (category = 'INTERVIEW'
                AND type IN (
                    'INTERVIEW_SCHEDULED',
                    'INTERVIEW_RESCHEDULED',
                    'INTERVIEW_CONFIRMED',
                    'INTERVIEW_DECLINED',
                    'INTERVIEW_COMPLETED',
                    'INTERVIEW_CANCELLED',
                    'INTERVIEW_NO_SHOW',
                    'INTERVIEW_AUTO_CANCELLED'
                )
                AND source_type = 'INTERVIEW_EVENT'
                AND action_kind = 'INTERVIEW_DETAIL')
            OR (category = 'SYSTEM'
                AND type = 'SYSTEM_ANNOUNCEMENT'
                AND source_type = 'SYSTEM_ANNOUNCEMENT'
                AND action_kind = 'NONE')
        );

DROP TABLE user_follow;
DROP TABLE community_post_view_history;
DROP TABLE community_post_favorite;
DROP TABLE community_post_like;
DROP TABLE community_comment;
DROP TABLE community_post;
