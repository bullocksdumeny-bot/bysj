CREATE TABLE process_version (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_definition_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    form_version_id BIGINT NOT NULL,
    dsl_json JSON NOT NULL,
    published_by BIGINT NOT NULL,
    published_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    warnings_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_process_version UNIQUE (process_definition_id, version_no),
    CONSTRAINT fk_process_version_definition FOREIGN KEY (process_definition_id) REFERENCES workflow_definition(id),
    CONSTRAINT fk_process_version_form FOREIGN KEY (form_version_id) REFERENCES form_version(id),
    CONSTRAINT fk_process_version_publisher FOREIGN KEY (published_by) REFERENCES identity_user(id)
);

ALTER TABLE workflow_definition ADD COLUMN active_version_id BIGINT NULL AFTER form_version_id;

INSERT INTO process_version(process_definition_id, version_no, form_version_id, dsl_json,
                            published_by, published_at, warnings_confirmed)
SELECT id, 1, form_version_id, dsl_json, published_by, published_at, warnings_confirmed
FROM workflow_definition
WHERE status = 'PUBLISHED' AND published_by IS NOT NULL;

UPDATE workflow_definition d
JOIN process_version v ON v.process_definition_id = d.id AND v.version_no = 1
SET d.active_version_id = v.id;

ALTER TABLE workflow_definition
    ADD CONSTRAINT fk_workflow_definition_active_version
        FOREIGN KEY (active_version_id) REFERENCES process_version(id);

CREATE TABLE process_instance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_definition_id BIGINT NOT NULL,
    process_version_id BIGINT NOT NULL,
    form_instance_id BIGINT NOT NULL,
    form_version_id BIGINT NOT NULL,
    applicant_user_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    current_node_id VARCHAR(64) NULL,
    return_node_id VARCHAR(64) NULL,
    form_data_json JSON NOT NULL,
    started_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    completed_at TIMESTAMP(6) NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_process_instance_definition FOREIGN KEY (process_definition_id) REFERENCES workflow_definition(id),
    CONSTRAINT fk_process_instance_version FOREIGN KEY (process_version_id) REFERENCES process_version(id),
    CONSTRAINT fk_process_instance_form_instance FOREIGN KEY (form_instance_id) REFERENCES form_instance(id),
    CONSTRAINT fk_process_instance_form_version FOREIGN KEY (form_version_id) REFERENCES form_version(id),
    CONSTRAINT fk_process_instance_applicant FOREIGN KEY (applicant_user_id) REFERENCES identity_user(id),
    INDEX idx_process_instance_applicant (applicant_user_id, started_at),
    INDEX idx_process_instance_status (status, updated_at)
);

CREATE TABLE task_instance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_instance_id BIGINT NOT NULL,
    node_id VARCHAR(64) NOT NULL,
    node_name VARCHAR(128) NOT NULL,
    node_type VARCHAR(16) NOT NULL,
    assignee_user_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    result_comment VARCHAR(500) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    handled_at TIMESTAMP(6) NULL,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_task_instance_process FOREIGN KEY (process_instance_id) REFERENCES process_instance(id),
    CONSTRAINT fk_task_instance_assignee FOREIGN KEY (assignee_user_id) REFERENCES identity_user(id),
    INDEX idx_task_assignee_status (assignee_user_id, status, created_at),
    INDEX idx_task_process (process_instance_id, created_at)
);

CREATE TABLE transition_history (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_instance_id BIGINT NOT NULL,
    task_instance_id BIGINT NULL,
    event_type VARCHAR(32) NOT NULL,
    from_node_id VARCHAR(64) NULL,
    to_node_id VARCHAR(64) NULL,
    actor_user_id BIGINT NULL,
    detail_json JSON NULL,
    occurred_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_transition_process FOREIGN KEY (process_instance_id) REFERENCES process_instance(id),
    CONSTRAINT fk_transition_task FOREIGN KEY (task_instance_id) REFERENCES task_instance(id),
    CONSTRAINT fk_transition_actor FOREIGN KEY (actor_user_id) REFERENCES identity_user(id),
    INDEX idx_transition_process (process_instance_id, occurred_at, id)
);

CREATE TABLE cc_notification (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_instance_id BIGINT NOT NULL,
    node_id VARCHAR(64) NOT NULL,
    recipient_user_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at TIMESTAMP(6) NULL,
    CONSTRAINT fk_cc_process FOREIGN KEY (process_instance_id) REFERENCES process_instance(id),
    CONSTRAINT fk_cc_recipient FOREIGN KEY (recipient_user_id) REFERENCES identity_user(id),
    CONSTRAINT uk_cc_delivery UNIQUE (process_instance_id, node_id, recipient_user_id)
);

INSERT INTO identity_permission(code, name, description) VALUES
('workflow:apply', '发起事务', '选择已发布事务并提交申请'),
('workflow:task:handle', '办理任务', '处理分配给自己的审批或人工办理任务'),
('workflow:instance:read', '查看流程实例', '查看有权访问的流程进度与历史');

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r CROSS JOIN identity_permission p
WHERE r.code = 'SYSTEM_ADMIN' AND p.code LIKE 'workflow:%'
  AND NOT EXISTS (
      SELECT 1 FROM identity_role_permission rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p
    ON p.code IN ('workflow:apply', 'workflow:instance:read')
WHERE r.code = 'STUDENT';

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p
    ON p.code IN ('workflow:task:handle', 'workflow:instance:read')
WHERE r.code IN ('COUNSELOR', 'DEPARTMENT_LEADER', 'LAB_ADMIN');
