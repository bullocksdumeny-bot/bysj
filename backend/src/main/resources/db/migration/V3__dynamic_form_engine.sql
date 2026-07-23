CREATE TABLE form_definition (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(500) NULL,
    status VARCHAR(16) NOT NULL,
    active_version_id BIGINT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_form_definition_code UNIQUE (code),
    CONSTRAINT fk_form_definition_creator FOREIGN KEY (created_by) REFERENCES identity_user(id)
);

CREATE TABLE form_version (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    form_definition_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    schema_json JSON NOT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    published_by BIGINT NULL,
    published_at TIMESTAMP(6) NULL,
    CONSTRAINT uk_form_version UNIQUE (form_definition_id, version_no),
    CONSTRAINT fk_form_version_definition FOREIGN KEY (form_definition_id) REFERENCES form_definition(id),
    CONSTRAINT fk_form_version_creator FOREIGN KEY (created_by) REFERENCES identity_user(id),
    CONSTRAINT fk_form_version_publisher FOREIGN KEY (published_by) REFERENCES identity_user(id)
);

ALTER TABLE form_definition
    ADD CONSTRAINT fk_form_definition_active_version
    FOREIGN KEY (active_version_id) REFERENCES form_version(id);

CREATE TABLE form_file (
    id CHAR(36) NOT NULL PRIMARY KEY,
    uploader_user_id BIGINT NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    storage_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(128) NOT NULL,
    size_bytes BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_form_file_uploader FOREIGN KEY (uploader_user_id) REFERENCES identity_user(id),
    CONSTRAINT uk_form_file_storage_name UNIQUE (storage_name)
);

CREATE TABLE form_instance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    form_definition_id BIGINT NOT NULL,
    form_version_id BIGINT NOT NULL,
    applicant_user_id BIGINT NOT NULL,
    data_json JSON NOT NULL,
    submitted_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_form_instance_definition FOREIGN KEY (form_definition_id) REFERENCES form_definition(id),
    CONSTRAINT fk_form_instance_version FOREIGN KEY (form_version_id) REFERENCES form_version(id),
    CONSTRAINT fk_form_instance_applicant FOREIGN KEY (applicant_user_id) REFERENCES identity_user(id),
    INDEX idx_form_instance_applicant (applicant_user_id, submitted_at),
    INDEX idx_form_instance_version (form_version_id)
);

INSERT INTO identity_permission(code, name, description) VALUES
('form:definition:read', '查看表单定义', '查看表单草稿与版本'),
('form:definition:write', '维护表单定义', '创建和修改表单草稿'),
('form:definition:publish', '发布表单定义', '发布和停用表单'),
('form:instance:read', '查看表单实例', '查看申请数据和版本快照'),
('form:submit', '提交表单', '填写和提交已发布表单'),
('form:data:sensitive', '查看敏感表单数据', '查看未脱敏的敏感字段');

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r CROSS JOIN identity_permission p
WHERE r.code = 'SYSTEM_ADMIN'
  AND p.code LIKE 'form:%';

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p
    ON p.code IN ('form:definition:read', 'form:definition:write', 'form:instance:read')
WHERE r.code = 'PROCESS_DESIGNER';

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p
    ON p.code IN ('form:definition:read', 'form:definition:publish', 'form:instance:read')
WHERE r.code = 'PROCESS_REVIEWER';

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p ON p.code = 'form:submit'
WHERE r.code = 'STUDENT';

