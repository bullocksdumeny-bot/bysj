# 数据库与迁移

## Flyway 基线

数据库结构仅通过 `backend/src/main/resources/db/migration` 中的 Flyway 迁移管理。应用使用
MySQL 8；开发、测试和生产不得使用 `ddl-auto` 修改结构。

阶段 6.1 使用 `V7__submission_rounds_and_form_revisions.sql`，同时支持空库从 V1 顺序创建和已有
V6 数据库向前升级。

## V7 数据迁移

升级按以下顺序执行：

1. 创建 `form_instance_revision`；
2. 将每条原 `form_instance.data_json` 复制为 Revision 1，并生成 SHA-256 校验和；
3. 回填 `form_instance.current_revision_id`；
4. 回填 `process_instance.current_round=1` 和 `current_form_revision_id`；
5. 给任务、流转历史和抄送补充 `round_number=1`；
6. 删除 `form_instance.data_json`、`process_instance.form_data_json` 和旧退回节点字段。

迁移后数据正文只存在于 `form_instance_revision.data_json`。两个当前指针保证查询和条件执行读取同一
修订。`form_instance.current_revision_id` 在物理结构上允许 `NULL`，用于解决首次插入表单实例并取得
自增 ID 后才能创建修订的循环外键；应用在同一事务内立即回填，任何成功提交的业务记录都必须有当前修订。
`process_instance.current_form_revision_id` 为非空外键。

修订由 `FormRevisionService` 只追加创建，不提供更新或删除业务入口。`revision_number` 在同一表单实例内
唯一，任务和历史通过轮次保留跨轮次可追溯性。

## 升级验证

- 空库测试执行 V1 至 V7 并检查关键表；
- 升级测试先将隔离数据库迁移到 V6、写入旧格式运行实例，再启动当前应用完成 V7；
- 升级后检查 Revision 1、当前指针和轮次，并继续处理旧待办直到流程完成。

生产升级前仍应执行数据库备份，并先在脱敏副本上演练 V7 的执行时间和锁影响。
