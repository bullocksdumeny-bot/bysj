ALTER TABLE workflow_definition
    ADD COLUMN lifecycle_status VARCHAR(24) NOT NULL DEFAULT 'DRAFT' AFTER status,
    ADD COLUMN tested_by BIGINT NULL,
    ADD COLUMN tested_at TIMESTAMP(6) NULL,
    ADD COLUMN test_comment VARCHAR(1000) NULL,
    ADD COLUMN review_comment VARCHAR(1000) NULL,
    ADD CONSTRAINT fk_workflow_tested_by FOREIGN KEY (tested_by) REFERENCES identity_user(id);

UPDATE workflow_definition SET lifecycle_status = status;

ALTER TABLE process_version
    ADD COLUMN lifecycle_status VARCHAR(24) NOT NULL DEFAULT 'PUBLISHED' AFTER version_no,
    ADD COLUMN created_by BIGINT NULL,
    ADD COLUMN tested_by BIGINT NULL,
    ADD COLUMN tested_at TIMESTAMP(6) NULL,
    ADD COLUMN test_comment VARCHAR(1000) NULL,
    ADD COLUMN reviewed_by BIGINT NULL,
    ADD COLUMN reviewed_at TIMESTAMP(6) NULL,
    ADD COLUMN review_comment VARCHAR(1000) NULL,
    ADD CONSTRAINT fk_process_version_creator FOREIGN KEY (created_by) REFERENCES identity_user(id),
    ADD CONSTRAINT fk_process_version_tester FOREIGN KEY (tested_by) REFERENCES identity_user(id),
    ADD CONSTRAINT fk_process_version_reviewer FOREIGN KEY (reviewed_by) REFERENCES identity_user(id);

UPDATE process_version SET created_by = published_by, reviewed_by = published_by,
    reviewed_at = published_at, lifecycle_status = 'PUBLISHED';

INSERT INTO identity_permission(code, name, description) VALUES
('workflow:test', '流程测试', '执行确定性流程测试并提交测试结果'),
('workflow:review', '流程审核', '审核流程版本并填写审核意见'),
('workflow:version:diff', '版本差异', '查看流程版本结构化差异和影响分析')
ON DUPLICATE KEY UPDATE name=VALUES(name), description=VALUES(description);

INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM identity_role r JOIN identity_permission p
    ON p.code IN ('workflow:test','workflow:version:diff')
WHERE r.code IN ('PROCESS_DESIGNER','PROCESS_REVIEWER','SYSTEM_ADMIN')
  AND NOT EXISTS (SELECT 1 FROM identity_role_permission rp WHERE rp.role_id=r.id AND rp.permission_id=p.id);
