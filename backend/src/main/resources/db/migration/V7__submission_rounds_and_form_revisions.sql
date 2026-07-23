CREATE TABLE form_instance_revision (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    form_instance_id BIGINT NOT NULL,
    form_version_id BIGINT NOT NULL,
    revision_number INT NOT NULL,
    submission_type VARCHAR(24) NOT NULL,
    source_task_id BIGINT NULL,
    data_json JSON NOT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    checksum CHAR(64) NULL,
    CONSTRAINT uk_form_instance_revision UNIQUE (form_instance_id, revision_number),
    CONSTRAINT fk_form_revision_instance FOREIGN KEY (form_instance_id) REFERENCES form_instance(id),
    CONSTRAINT fk_form_revision_version FOREIGN KEY (form_version_id) REFERENCES form_version(id),
    CONSTRAINT fk_form_revision_source_task FOREIGN KEY (source_task_id) REFERENCES task_instance(id),
    CONSTRAINT fk_form_revision_creator FOREIGN KEY (created_by) REFERENCES identity_user(id),
    INDEX idx_form_revision_version (form_version_id)
);

INSERT INTO form_instance_revision(
    form_instance_id, form_version_id, revision_number, submission_type,
    source_task_id, data_json, created_by, created_at, checksum
)
SELECT id, form_version_id, 1, 'INITIAL', NULL, data_json,
       applicant_user_id, submitted_at, SHA2(CAST(data_json AS CHAR CHARACTER SET utf8mb4), 256)
FROM form_instance;

ALTER TABLE form_instance ADD COLUMN current_revision_id BIGINT NULL AFTER form_version_id;

UPDATE form_instance fi
JOIN form_instance_revision revision
  ON revision.form_instance_id = fi.id AND revision.revision_number = 1
SET fi.current_revision_id = revision.id;

ALTER TABLE form_instance
    ADD CONSTRAINT fk_form_instance_current_revision
        FOREIGN KEY (current_revision_id) REFERENCES form_instance_revision(id),
    DROP COLUMN data_json;

ALTER TABLE process_instance
    ADD COLUMN current_round INT NOT NULL DEFAULT 1 AFTER applicant_user_id,
    ADD COLUMN current_form_revision_id BIGINT NULL AFTER form_version_id;

UPDATE process_instance process
JOIN form_instance form ON form.id = process.form_instance_id
SET process.current_form_revision_id = form.current_revision_id,
    process.current_round = 1;

ALTER TABLE process_instance
    MODIFY current_form_revision_id BIGINT NOT NULL,
    ADD CONSTRAINT fk_process_instance_current_revision
        FOREIGN KEY (current_form_revision_id) REFERENCES form_instance_revision(id),
    DROP COLUMN return_node_id,
    DROP COLUMN form_data_json;

ALTER TABLE task_instance
    ADD COLUMN round_number INT NOT NULL DEFAULT 1 AFTER process_instance_id;

ALTER TABLE transition_history
    ADD COLUMN round_number INT NOT NULL DEFAULT 1 AFTER process_instance_id;

ALTER TABLE cc_notification
    DROP INDEX uk_cc_delivery,
    ADD COLUMN round_number INT NOT NULL DEFAULT 1 AFTER process_instance_id,
    ADD CONSTRAINT uk_cc_delivery_round
        UNIQUE (process_instance_id, round_number, node_id, recipient_user_id);
