-- TASK-0038 / MySQL 8.0
-- Public community, applicant-owned drafts/interactions, history and follows.

CREATE TABLE community_post (
    id BIGINT NOT NULL AUTO_INCREMENT,
    author_id BIGINT NOT NULL,
    category_id SMALLINT UNSIGNED NOT NULL,
    title VARCHAR(120) NOT NULL,
    summary VARCHAR(300) NULL,
    tags VARCHAR(255) NULL,
    content MEDIUMTEXT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    view_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    like_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    comment_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    favorite_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    is_hot BOOLEAN NOT NULL DEFAULT FALSE,
    is_featured BOOLEAN NOT NULL DEFAULT FALSE,
    published_at DATETIME(3) NULL,
    deleted_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_community_post_public
        (status, deleted_at, category_id, published_at DESC, id DESC),
    KEY idx_community_post_author
        (author_id, deleted_at, status, updated_at DESC, id DESC),
    CONSTRAINT fk_community_post_author
        FOREIGN KEY (author_id) REFERENCES applicant_account(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_community_post_category CHECK (category_id BETWEEN 1 AND 20),
    CONSTRAINT chk_community_post_title CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 2 AND 120),
    CONSTRAINT chk_community_post_summary
        CHECK (summary IS NULL OR CHAR_LENGTH(TRIM(summary)) BETWEEN 1 AND 300),
    CONSTRAINT chk_community_post_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 50000),
    CONSTRAINT chk_community_post_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT chk_community_post_publish_time
        CHECK ((status = 'DRAFT' AND published_at IS NULL)
            OR (status = 'PUBLISHED' AND published_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE community_comment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    post_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    parent_id BIGINT NULL,
    content VARCHAR(1000) NOT NULL,
    deleted_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_community_comment_post (post_id, deleted_at, created_at, id),
    CONSTRAINT fk_community_comment_post
        FOREIGN KEY (post_id) REFERENCES community_post(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_community_comment_author
        FOREIGN KEY (author_id) REFERENCES applicant_account(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_community_comment_parent
        FOREIGN KEY (parent_id) REFERENCES community_comment(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_community_comment_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 1000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE community_post_like (
    id BIGINT NOT NULL AUTO_INCREMENT,
    post_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_community_post_like (post_id, user_id),
    KEY idx_community_post_like_user (user_id, active, updated_at DESC),
    CONSTRAINT fk_community_post_like_post
        FOREIGN KEY (post_id) REFERENCES community_post(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_community_post_like_user
        FOREIGN KEY (user_id) REFERENCES applicant_account(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE community_post_favorite (
    id BIGINT NOT NULL AUTO_INCREMENT,
    post_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_community_post_favorite (post_id, user_id),
    KEY idx_community_post_favorite_user (user_id, active, updated_at DESC),
    CONSTRAINT fk_community_post_favorite_post
        FOREIGN KEY (post_id) REFERENCES community_post(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_community_post_favorite_user
        FOREIGN KEY (user_id) REFERENCES applicant_account(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE community_post_view_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    post_id BIGINT NOT NULL,
    viewed_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_community_post_history (user_id, post_id),
    KEY idx_community_post_history_user (user_id, viewed_at DESC, id DESC),
    CONSTRAINT fk_community_post_history_user
        FOREIGN KEY (user_id) REFERENCES applicant_account(id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_community_post_history_post
        FOREIGN KEY (post_id) REFERENCES community_post(id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_follow (
    id BIGINT NOT NULL AUTO_INCREMENT,
    follower_id BIGINT NOT NULL,
    followee_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_follow (follower_id, followee_id),
    KEY idx_user_follow_follower (follower_id, active, updated_at DESC),
    KEY idx_user_follow_followee (followee_id, active, updated_at DESC),
    CONSTRAINT fk_user_follow_follower
        FOREIGN KEY (follower_id) REFERENCES applicant_account(id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_user_follow_followee
        FOREIGN KEY (followee_id) REFERENCES applicant_account(id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT chk_user_follow_self CHECK (follower_id <> followee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE notification
    DROP CHECK chk_notification_action_resource,
    DROP CHECK chk_notification_category,
    DROP CHECK chk_notification_type_source,
    ADD CONSTRAINT chk_notification_action_resource
        CHECK ((action_kind = 'NONE' AND action_resource_id IS NULL)
            OR (action_kind IN (
                    'APPLICATION_DETAIL',
                    'INTERVIEW_DETAIL',
                    'COMMUNITY_POST'
                )
                AND action_resource_id IS NOT NULL
                AND action_resource_id > 0)),
    ADD CONSTRAINT chk_notification_category
        CHECK (category IN ('APPLICATION', 'INTERVIEW', 'SYSTEM', 'COMMUNITY')),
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
            OR (category = 'COMMUNITY'
                AND source_type = 'COMMUNITY_INTERACTION'
                AND (
                    (type IN (
                        'COMMUNITY_POST_LIKED',
                        'COMMUNITY_POST_COMMENTED'
                    ) AND action_kind = 'COMMUNITY_POST')
                    OR (type = 'COMMUNITY_USER_FOLLOWED'
                        AND action_kind = 'NONE')
                ))
        );
