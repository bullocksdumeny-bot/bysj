# 流程发布治理

## 生命周期

流程草稿按以下顺序推进：

`DRAFT → READY_FOR_TEST → TEST_PASSED → PENDING_REVIEW → PUBLISHED → DISABLED`

- 设计者只能编辑 `DRAFT`，提交测试前必须通过确定性验证。
- 测试通过保存测试人、测试时间和测试说明。
- 送审后只能由审核者处理；审核者 ID 不得等于创建者 ID，并保存审核意见和时间。
- `PUBLISHED` 版本不可原地修改。新需求必须从已发布版本创建新的可编辑草稿。
- `DISABLED` 版本不再出现在新申请入口，但已有 `process_instance.process_version_id` 继续读取原快照运行。

接口位于 `/api/v1/admin/processes/{id}`：`ready-for-test`、`test-passed`、`submit-review`、`publish`、`disable` 和 `revision`。

## 结构化版本差异

`GET /api/v1/admin/processes/versions/{fromVersionId}/diff/{toVersionId}` 解析两份 DSL 和表单 Schema，按稳定节点 ID、连线端点/条件、字段 stableKey、办理人规则和节点时限比较，不对格式化 JSON 文本做字符串 diff。

报告分为 `ERROR`、`WARNING`、`INFO`：

- 删除仍被条件引用的字段是 `ERROR`，必须修复后才能送测；
- 字段类型变化、条件阈值变化、办理人和时限变化是 `WARNING`；
- 新增字段/节点、旧版本运行实例数和需重新执行历史测试用例是 `INFO`。

影响分析同时列出条件引用、历史测试用例复测提示、使用旧版本的运行实例数量和潜在路线变化。
