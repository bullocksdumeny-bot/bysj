# 阶段七：任务中心与通知可靠性

## 任务中心

`GET /api/v1/runtime/task-center?box=TODO&page=1&size=20` 提供分页任务查询。`box` 支持：

- `TODO`：当前实际办理人的待办
- `DONE`：本人已处理或已取消任务
- `STARTED`：本人发起流程中的任务
- `OVERDUE`：本人已超时任务

查询按创建时间倒序，页码从 1 开始，单页上限 100。SQL 条件始终包含当前用户，流程详情仍执行申请人、历史办理人或治理权限检查，修改 ID 不能读取他人申请。

任务响应保留流程实例、流程版本、轮次和节点信息；实例详情保留当前表单修订与历史轮次。原有 `/tasks/mine` 接口继续兼容旧前端。

## 异常办理人与任务操作

- `POST /tasks/{id}/transfer`：当前办理人只能转给该节点解析出的合法候选人；禁用账号、申请人自审和非候选人都会拒绝。
- `POST /delegations`：创建时间范围代理。代理人必须启用，结束时间严格晚于开始时间，直接反向重叠代理会被拒绝，避免两节点循环。
- `POST /tasks/{id}/nudge`：只写催办操作记录，不修改任务归属。

任务保存 `original_assignee_user_id` 与 `actual_assignee_user_id`。转办和委托均写入 `task_operation`，包含原办理人、实际办理人、操作者、目标、原因和时间。抢办、或签、会签和负载分配不在本阶段。

办理人解析为空时，实例进入 `WAITING_ASSIGNMENT`，保留当前节点和流程事实；系统不会偷偷改派 SYSTEM_ADMIN，也不会丢失任务。

## 时限

节点 `timeLimitMinutes` 生成 `due_at` 和中点 `reminder_at`。第一版使用自然时间；`TaskDeadlineJob` 周期扫描并把到期待办置为 `OVERDUE`，未来可通过 `TimePolicy` 接入工作日历。提醒和升级对象保留在任务字段中，尚不调用邮件、短信等外部服务。

## 通知可靠性

CC 和后续提醒先在业务事务中写入 `user_notification` 和 `notification_outbox`，提交后才允许 WebSocket 消费者推送。outbox 使用唯一 `event_key`、状态、重试次数和下次重试时间保证幂等；推送失败只更新 outbox，不回滚已经提交的流程事务。用户断线时仍可通过 `GET /notifications/mine` 查询未读消息，`POST /notifications/{id}/read` 仅能标记自己的消息。

当前没有接入邮件、短信或真实 WebSocket 外部服务，outbox 是后续推送适配器的可靠边界。
