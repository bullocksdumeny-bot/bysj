CREATE TABLE ai_workflow_session (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    owner_user_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    requirement_text TEXT NOT NULL,
    assumptions_json TEXT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_ai_session_owner FOREIGN KEY (owner_user_id) REFERENCES identity_user(id)
);

CREATE INDEX idx_ai_session_owner ON ai_workflow_session(owner_user_id, updated_at);

CREATE TABLE ai_workflow_revision (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    revision_no INT NOT NULL,
    source VARCHAR(32) NOT NULL,
    form_draft_json LONGTEXT NULL,
    process_draft_json LONGTEXT NULL,
    validation_json LONGTEXT NULL,
    simulation_json LONGTEXT NULL,
    patch_json LONGTEXT NULL,
    model VARCHAR(128) NULL,
    prompt_template_version VARCHAR(64) NULL,
    latency_ms BIGINT NULL,
    input_tokens INT NULL,
    output_tokens INT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_ai_revision_no (session_id, revision_no),
    CONSTRAINT fk_ai_revision_session FOREIGN KEY (session_id) REFERENCES ai_workflow_session(id)
);

CREATE INDEX idx_ai_revision_session ON ai_workflow_revision(session_id, revision_no);
