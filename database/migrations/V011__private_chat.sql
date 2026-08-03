CREATE TABLE private_message
(
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    client_message_id   VARCHAR(64)  NOT NULL,
    sender_type         VARCHAR(16)  NOT NULL,
    sender_id           BIGINT       NOT NULL,
    receiver_type       VARCHAR(16)  NOT NULL,
    receiver_id         BIGINT       NOT NULL,
    content             VARCHAR(2000) NOT NULL,
    read_at             DATETIME(3)           DEFAULT NULL,
    sender_deleted_at   DATETIME(3)           DEFAULT NULL,
    receiver_deleted_at DATETIME(3)           DEFAULT NULL,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_private_message_sender_client
        (sender_type, sender_id, client_message_id),
    KEY idx_private_message_receiver_unread
        (receiver_type, receiver_id, read_at, created_at DESC, id DESC),
    KEY idx_private_message_sender_conversation
        (sender_type, sender_id, receiver_type, receiver_id, created_at DESC, id DESC),
    KEY idx_private_message_receiver_conversation
        (receiver_type, receiver_id, sender_type, sender_id, created_at DESC, id DESC),
    CONSTRAINT chk_private_message_sender_type
        CHECK (sender_type IN ('USER', 'ENTERPRISE')),
    CONSTRAINT chk_private_message_receiver_type
        CHECK (receiver_type IN ('USER', 'ENTERPRISE')),
    CONSTRAINT chk_private_message_cross_type
        CHECK (sender_type <> receiver_type),
    CONSTRAINT chk_private_message_client_id
        CHECK (CHAR_LENGTH(TRIM(client_message_id)) BETWEEN 8 AND 64),
    CONSTRAINT chk_private_message_content
        CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 2000)
) ENGINE = InnoDB;
