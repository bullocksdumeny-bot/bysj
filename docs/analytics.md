# 阶段十三：运行数据统计与流程改进建议

统计接口 `GET /api/v1/analytics/runtime` 使用 SQL 聚合 `process_instance` 与 `task_instance`，支持流程、版本和时间范围筛选。部门筛选应通过申请人部门条件扩展查询；当前没有数据时所有数值为 0，不绘制趋势线。

口径：申请数为实例数；完成率/驳回率/撤回率以实例终态为分母；总办理时间为 started_at 至 completed_at；节点处理时间为 task created_at 至 handled_at；超时率按 TIMEOUT 任务统计；退回次数来自 transition_history 的 RETURN 事件。建议必须展示统计依据，事实与推测分开，且只能创建新草稿，不能修改正式版本。
