CREATE TABLE identity_department (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    parent_id BIGINT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    leader_user_id BIGINT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_department_code UNIQUE (code),
    CONSTRAINT fk_department_parent FOREIGN KEY (parent_id) REFERENCES identity_department(id)
);

CREATE TABLE identity_user (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(128) NOT NULL,
    email VARCHAR(255) NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_user_username UNIQUE (username),
    CONSTRAINT uk_user_email UNIQUE (email)
);

ALTER TABLE identity_department
    ADD CONSTRAINT fk_department_leader FOREIGN KEY (leader_user_id) REFERENCES identity_user(id);

CREATE TABLE identity_role (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(255) NULL,
    built_in BOOLEAN NOT NULL DEFAULT FALSE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_role_code UNIQUE (code)
);

CREATE TABLE identity_permission (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(128) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(255) NULL,
    CONSTRAINT uk_permission_code UNIQUE (code)
);

CREATE TABLE identity_user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES identity_user(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES identity_role(id) ON DELETE CASCADE
);

CREATE TABLE identity_role_permission (
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES identity_role(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permission_permission FOREIGN KEY (permission_id) REFERENCES identity_permission(id) ON DELETE CASCADE
);

CREATE TABLE identity_user_department (
    user_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    primary_department BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, department_id),
    CONSTRAINT fk_user_department_user FOREIGN KEY (user_id) REFERENCES identity_user(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_department_department FOREIGN KEY (department_id) REFERENCES identity_department(id) ON DELETE CASCADE
);

CREATE TABLE identity_refresh_token (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    family_id CHAR(36) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    revoked_at TIMESTAMP(6) NULL,
    replaced_by_hash CHAR(64) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_ip VARCHAR(64) NULL,
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES identity_user(id) ON DELETE CASCADE,
    INDEX idx_refresh_user (user_id),
    INDEX idx_refresh_family (family_id)
);

CREATE TABLE audit_record (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    actor_user_id BIGINT NULL,
    actor_username VARCHAR(64) NULL,
    action VARCHAR(32) NOT NULL,
    object_type VARCHAR(64) NOT NULL,
    object_id VARCHAR(128) NULL,
    result VARCHAR(16) NOT NULL,
    detail VARCHAR(1000) NULL,
    request_id VARCHAR(64) NULL,
    ip_address VARCHAR(64) NULL,
    occurred_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_audit_actor_time (actor_user_id, occurred_at),
    INDEX idx_audit_object (object_type, object_id)
);

INSERT INTO identity_permission (code, name, description) VALUES
('identity:user:read', '查看用户', '查看用户及其组织关系'),
('identity:user:write', '维护用户', '创建和修改用户'),
('identity:department:read', '查看部门', '查看部门组织结构'),
('identity:department:write', '维护部门', '创建和修改部门'),
('identity:role:read', '查看角色', '查看角色和权限'),
('identity:role:write', '维护角色', '创建角色并分配权限'),
('audit:read', '查看审计', '查看关键操作审计记录'),
('workflow:design', '流程设计', '后续阶段使用的流程设计权限'),
('workflow:review', '流程复核', '后续阶段使用的流程复核权限'),
('workflow:publish', '流程发布', '后续阶段使用的流程发布权限');

INSERT INTO identity_role (code, name, description, built_in) VALUES
('SYSTEM_ADMIN', '系统管理员', '维护身份、组织、权限和审计', TRUE),
('PROCESS_DESIGNER', '流程设计者', '设计校园事务流程', TRUE),
('PROCESS_REVIEWER', '流程复核者', '复核并发布流程', TRUE),
('STUDENT', '学生', '提交和查看本人事务', TRUE),
('COUNSELOR', '辅导员', '办理学生事务', TRUE),
('DEPARTMENT_LEADER', '部门负责人', '办理部门级事务', TRUE),
('LAB_ADMIN', '实验室管理员', '办理实验室相关事务', TRUE);

INSERT INTO identity_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM identity_role r CROSS JOIN identity_permission p
WHERE r.code = 'SYSTEM_ADMIN';

INSERT INTO identity_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p ON p.code = 'workflow:design'
WHERE r.code = 'PROCESS_DESIGNER';

INSERT INTO identity_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p
    ON p.code IN ('workflow:review', 'workflow:publish')
WHERE r.code = 'PROCESS_REVIEWER';
