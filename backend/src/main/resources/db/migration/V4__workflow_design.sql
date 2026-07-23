CREATE TABLE workflow_definition (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(500) NULL,
    form_version_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    dsl_json JSON NOT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_by BIGINT NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_workflow_definition_code UNIQUE (code),
    CONSTRAINT fk_workflow_definition_form_version FOREIGN KEY (form_version_id) REFERENCES form_version(id),
    CONSTRAINT fk_workflow_definition_creator FOREIGN KEY (created_by) REFERENCES identity_user(id),
    CONSTRAINT fk_workflow_definition_updater FOREIGN KEY (updated_by) REFERENCES identity_user(id),
    INDEX idx_workflow_form_version (form_version_id)
);

