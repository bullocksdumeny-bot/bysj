CREATE TABLE simulation_test_case (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_definition_id BIGINT NOT NULL,
    process_version_id BIGINT NOT NULL,
    form_data_json JSON NOT NULL,
    decisions_json JSON NOT NULL,
    expected_route_json JSON NOT NULL,
    expected_status VARCHAR(32) NOT NULL,
    source VARCHAR(24) NOT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_sim_case_definition FOREIGN KEY (process_definition_id) REFERENCES workflow_definition(id),
    CONSTRAINT fk_sim_case_version FOREIGN KEY (process_version_id) REFERENCES process_version(id),
    CONSTRAINT fk_sim_case_creator FOREIGN KEY (created_by) REFERENCES identity_user(id),
    INDEX idx_sim_case_version (process_version_id, created_at)
);

INSERT INTO identity_permission(code, name, description) VALUES
('workflow:simulate', '流程模拟', '执行无副作用流程模拟和回归测试')
ON DUPLICATE KEY UPDATE name=VALUES(name), description=VALUES(description);
INSERT INTO identity_role_permission(role_id, permission_id)
SELECT r.id,p.id FROM identity_role r JOIN identity_permission p ON p.code='workflow:simulate'
WHERE r.code IN ('SYSTEM_ADMIN','PROCESS_DESIGNER','PROCESS_REVIEWER')
AND NOT EXISTS (SELECT 1 FROM identity_role_permission rp WHERE rp.role_id=r.id AND rp.permission_id=p.id);
