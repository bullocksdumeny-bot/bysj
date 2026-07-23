CREATE INDEX idx_process_instance_filter ON process_instance(process_definition_id, process_version_id, started_at, status);
CREATE INDEX idx_task_runtime_metrics ON task_instance(process_instance_id, node_id, status, created_at, handled_at);
CREATE INDEX idx_transition_event_metrics ON transition_history(process_instance_id, event_type, occurred_at);
