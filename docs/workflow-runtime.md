# 工作流运行引擎

## 1. 运行态事实

- `process_version` 是发布时产生的不可变流程 DSL 与表单版本快照；老实例始终绑定原版本。
- `process_instance` 记录当前状态、节点、`current_round` 和 `current_form_revision_id`。
- `form_instance_revision` 是只追加的表单提交事实。首次提交和每次退回重提各生成一条修订，保存固定 `form_version_id`、修订号、提交类型、来源任务、创建者、时间、数据和校验和。
- `task_instance`、`transition_history`、`cc_notification` 均记录 `round_number`，历史不因重提删除。

表单数据只有一个权威来源：`form_instance_revision.data_json`。`form_instance` 和
`process_instance` 仅保存当前修订指针，不再各自维护可漂移的数据副本。条件计算只读取实例当前修订。

## 2. 集中状态机与事务

Controller 只做协议适配和权限检查，所有状态迁移集中在 `WorkflowRuntimeService`，且每次流转位于一个数据库事务中：

1. 首次提交生成 Revision 1，实例 `currentRound=1`，随后从 `START` 自动执行。
2. `CONDITION` 使用结构化规则读取当前修订；每次判断记录字段值、运算符、比较值和结果。
3. `CC` 生成非阻塞通知并继续推进。
4. 到 `APPROVAL` 或 `ACTION` 时生成一个独占待办。
5. 到 `END` 时实例进入 `COMPLETED`。

异常会回滚整次流转，不留下半完成任务或历史。任务处理先锁定任务与实例，再使用
`id + assignee_user_id + status=PENDING` 条件更新；重复点击或并发办理只有一个请求成功。

## 3. 轮次、退回与驳回

`APPROVAL` 支持：

- `APPROVE`：同意并继续；
- `REJECT`：实例进入终态 `REJECTED`，再次办理必须创建新实例；
- `RETURN_FOR_MODIFICATION`：当前任务进入 `RETURNED`，实例进入
  `WAITING_RESUBMISSION`。

申请人重提时仍按实例绑定的原表单版本校验，并在同一事务中：

1. 创建 `RESUBMISSION` 类型的不可变新修订；
2. `currentRound + 1`，更新两个当前修订指针；
3. 取消上一轮仍为 `PENDING` 的残留任务；
4. 从 `START` 重新执行，重新计算全部条件并生成新一轮任务。

这不是回到原审批节点，因此修改后的数据可以选择不同路线。第一轮任务、意见和条件事实继续可查。
`ACTION` 只接受 `COMPLETE`。

## 4. 办理人和抄送策略

指定角色可能解析出多人，当前任务模式明确为 `SINGLE_DETERMINISTIC`：过滤无资格人员后按稳定用户
ID 排序并选择第一人，不代表会签或抢办。

- `AssigneePolicy` 用于阻塞型人工任务：`APPROVAL` 禁止申请人自审，
  `ACTION` 默认禁止申请人办理自己的关键任务。
- `CcRecipientPolicy` 独立用于通知：允许申请人本人接收抄送。

候选人解析仍由 `AssigneeResolver` 提供，当前支持指定用户、指定角色和申请人所在部门负责人。

## 5. 查询和解释

实例详情返回当前轮次、当前修订、全部修订摘要、任务和完整流转历史。每条任务和历史均带轮次。
`CONDITION_EVALUATED` 的详情是当时真正参与计算的事实，不从当前表单反推；敏感字段仍按权限脱敏，
日志与审计不输出完整表单数据。

主要 API：

- `POST /api/v1/runtime/processes/{definitionId}/instances`
- `POST /api/v1/runtime/instances/{id}/resubmit`
- `GET /api/v1/runtime/instances/{id}`
- `GET /api/v1/runtime/tasks/mine`
- `POST /api/v1/runtime/tasks/{id}/handle`

阶段 6.1 不包含申诉、驳回恢复、管理员复活、并行网关、会签和 AI 决策。

阶段七的任务中心、转办委托、节点时限与通知 outbox 见 [task-center.md](task-center.md)。
