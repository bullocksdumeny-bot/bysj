ALTER TABLE task_instance
    ADD COLUMN original_assignee_user_id BIGINT NULL AFTER assignee_user_id,
    ADD COLUMN actual_assignee_user_id BIGINT NULL AFTER original_assignee_user_id,
    ADD COLUMN due_at TIMESTAMP(6) NULL,
    ADD COLUMN reminder_at TIMESTAMP(6) NULL,
    ADD COLUMN escalation_user_id BIGINT NULL,
    ADD COLUMN overdue_at TIMESTAMP(6) NULL;

UPDATE task_instance SET original_assignee_user_id = assignee_user_id,
                         actual_assignee_user_id = assignee_user_id
WHERE original_assignee_user_id IS NULL;

ALTER TABLE task_instance
    ADD CONSTRAINT fk_task_original_assignee FOREIGN KEY (original_assignee_user_id) REFERENCES identity_user(id),
    ADD CONSTRAINT fk_task_actual_assignee FOREIGN KEY (actual_assignee_user_id) REFERENCES identity_user(id),
    ADD CONSTRAINT fk_task_escalation_user FOREIGN KEY (escalation_user_id) REFERENCES identity_user(id),
    ADD INDEX idx_task_center_assignee (actual_assignee_user_id, status, created_at),
    ADD INDEX idx_task_deadline (status, due_at, reminder_at);

CREATE TABLE user_delegation (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    delegator_user_id BIGINT NOT NULL,
    delegate_user_id BIGINT NOT NULL,
    starts_at TIMESTAMP(6) NOT NULL,
    ends_at TIMESTAMP(6) NOT NULL,
    reason VARCHAR(500) NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_delegation_from FOREIGN KEY (delegator_user_id) REFERENCES identity_user(id),
    CONSTRAINT fk_delegation_to FOREIGN KEY (delegate_user_id) REFERENCES identity_user(id),
    CONSTRAINT ck_delegation_range CHECK (ends_at > starts_at),
    INDEX idx_delegation_active (delegator_user_id, enabled, starts_at, ends_at)
);

CREATE TABLE task_operation (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    task_instance_id BIGINT NOT NULL,
    operation_type VARCHAR(24) NOT NULL,
    original_assignee_user_id BIGINT NULL,
    actual_assignee_user_id BIGINT NULL,
    operator_user_id BIGINT NOT NULL,
    target_user_id BIGINT NULL,
    reason VARCHAR(500) NULL,
    operated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_task_operation_task FOREIGN KEY (task_instance_id) REFERENCES task_instance(id),
    CONSTRAINT fk_task_operation_operator FOREIGN KEY (operator_user_id) REFERENCES identity_user(id),
    INDEX idx_task_operation_task (task_instance_id, operated_at)
);

CREATE TABLE user_notification (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipient_user_id BIGINT NOT NULL,
    event_key VARCHAR(128) NOT NULL,
    notification_type VARCHAR(32) NOT NULL,
    title VARCHAR(200) NOT NULL,
    body VARCHAR(1000) NULL,
    reference_type VARCHAR(32) NULL,
    reference_id BIGINT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at TIMESTAMP(6) NULL,
    CONSTRAINT fk_user_notification_recipient FOREIGN KEY (recipient_user_id) REFERENCES identity_user(id),
    CONSTRAINT uk_user_notification_event UNIQUE (recipient_user_id, event_key),
    INDEX idx_user_notification_unread (recipient_user_id, read_at, created_at)
);

CREATE TABLE notification_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    event_key VARCHAR(128) NOT NULL UNIQUE,
    notification_id BIGINT NULL,
    event_type VARCHAR(32) NOT NULL,
    payload_json JSON NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    published_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_outbox_notification FOREIGN KEY (notification_id) REFERENCES user_notification(id),
    INDEX idx_outbox_pending (status, next_attempt_at)
);

INSERT INTO identity_permission(code, name, description) VALUES
('workflow:task:center', '任务中心', '查询本人任务、抄送和超时记录'),
('workflow:task:transfer', '任务转办', '将当前任务转给合法候选人'),
('workflow:task:delegate', '任务委托', '配置指定时间范围的任务代理')
ON DUPLICATE KEY UPDATE name=VALUES(name), description=VALUES(description);

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p
    ON p.code IN ('workflow:task:center', 'workflow:task:transfer', 'workflow:task:delegate')
WHERE r.code IN ('SYSTEM_ADMIN','COUNSELOR','DEPARTMENT_LEADER','LAB_ADMIN','STUDENT')
  AND NOT EXISTS (SELECT 1 FROM identity_role_permission rp WHERE rp.role_id=r.id AND rp.permission_id=p.id);
