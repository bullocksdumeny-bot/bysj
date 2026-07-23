ALTER TABLE workflow_definition
    ADD COLUMN published_by BIGINT NULL AFTER updated_at,
    ADD COLUMN published_at TIMESTAMP(6) NULL AFTER published_by,
    ADD COLUMN warnings_confirmed BOOLEAN NOT NULL DEFAULT FALSE AFTER published_at,
    ADD CONSTRAINT fk_workflow_definition_publisher
        FOREIGN KEY (published_by) REFERENCES identity_user(id);
