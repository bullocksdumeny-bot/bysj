# 阶段十四性能基线

新增 `V12__quality_indexes.sql`：流程实例筛选、任务运行统计和流转历史事件均增加组合索引。

基线命令：

```powershell
cd backend
mvn verify
```

待办查询使用分页接口；流程历史应按实例和时间分页。大表单/DSL 只保存版本快照并避免日志序列化；统计查询使用聚合 SQL，不在 Java 中逐实例加载。Redis 仅用于令牌/短期缓存，不能作为流程事实来源。

前端已使用路由懒加载；生产构建仍需关注 vendor chunk 超过 500KB 的警告，并逐步通过 manualChunks 和 Element Plus 按需引入拆分。所有管理页面应提供加载、空数据和错误状态。
