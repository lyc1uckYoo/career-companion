-- TASK-0045 / MySQL 8.0
-- Durable Agent workflow, structured plan revisions and tracked steps.

CREATE TABLE nana_agent_workflow
(
    workflow_id         VARCHAR(36)  NOT NULL,
    conversation_id     VARCHAR(36)  NOT NULL,
    assistant_message_id VARCHAR(36) NOT NULL,
    trace_id            VARCHAR(36)  NOT NULL,
    goal                VARCHAR(500) NOT NULL,
    status              VARCHAR(24)  NOT NULL,
    current_revision    INT          NOT NULL DEFAULT 1,
    failure_code        VARCHAR(80)  NULL,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    completed_at        DATETIME(3)  NULL,
    PRIMARY KEY (workflow_id),
    UNIQUE KEY uk_nana_workflow_message (assistant_message_id),
    KEY idx_nana_workflow_conversation_created
        (conversation_id, created_at DESC),
    KEY idx_nana_workflow_trace (trace_id),
    CONSTRAINT fk_nana_workflow_conversation
        FOREIGN KEY (conversation_id)
        REFERENCES nana_conversation (conversation_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_nana_workflow_message
        FOREIGN KEY (assistant_message_id)
        REFERENCES nana_message (message_id)
        ON DELETE CASCADE,
    CONSTRAINT chk_nana_workflow_status
        CHECK (status IN (
            'RUNNING', 'COMPLETED', 'FAILED', 'CANCELLED', 'STEP_LIMIT'
        )),
    CONSTRAINT chk_nana_workflow_revision
        CHECK (current_revision > 0),
    CONSTRAINT chk_nana_workflow_goal
        CHECK (CHAR_LENGTH(TRIM(goal)) BETWEEN 1 AND 500)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE nana_agent_plan_revision
(
    workflow_id  VARCHAR(36)  NOT NULL,
    revision_no  INT          NOT NULL,
    reason       VARCHAR(500) NOT NULL,
    plan_json    JSON         NOT NULL,
    created_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (workflow_id, revision_no),
    CONSTRAINT fk_nana_plan_revision_workflow
        FOREIGN KEY (workflow_id)
        REFERENCES nana_agent_workflow (workflow_id)
        ON DELETE CASCADE,
    CONSTRAINT chk_nana_plan_revision_no CHECK (revision_no > 0),
    CONSTRAINT chk_nana_plan_revision_reason
        CHECK (CHAR_LENGTH(TRIM(reason)) BETWEEN 1 AND 500)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE nana_agent_plan_step
(
    step_id        VARCHAR(36)  NOT NULL,
    workflow_id    VARCHAR(36)  NOT NULL,
    revision_no    INT          NOT NULL,
    step_key       VARCHAR(64)  NOT NULL,
    ordinal_no     INT          NOT NULL,
    title          VARCHAR(200) NOT NULL,
    action_type    VARCHAR(24)  NOT NULL,
    tool_name      VARCHAR(100) NULL,
    success_criteria VARCHAR(500) NOT NULL,
    status         VARCHAR(24)  NOT NULL,
    attempt_no     INT          NOT NULL DEFAULT 0,
    trace_node_id  VARCHAR(36)  NULL,
    result_summary VARCHAR(500) NULL,
    error_code     VARCHAR(80)  NULL,
    started_at     DATETIME(3)  NULL,
    completed_at   DATETIME(3)  NULL,
    created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (step_id),
    UNIQUE KEY uk_nana_plan_step_key
        (workflow_id, revision_no, step_key),
    KEY idx_nana_plan_step_order
        (workflow_id, revision_no, ordinal_no),
    CONSTRAINT fk_nana_plan_step_revision
        FOREIGN KEY (workflow_id, revision_no)
        REFERENCES nana_agent_plan_revision (workflow_id, revision_no)
        ON DELETE CASCADE,
    CONSTRAINT chk_nana_plan_step_ordinal CHECK (ordinal_no > 0),
    CONSTRAINT chk_nana_plan_step_action
        CHECK (action_type IN ('DECIDE', 'TOOL', 'CLARIFY', 'RESPOND')),
    CONSTRAINT chk_nana_plan_step_status
        CHECK (status IN (
            'PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED', 'SKIPPED'
        )),
    CONSTRAINT chk_nana_plan_step_attempt CHECK (attempt_no >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
