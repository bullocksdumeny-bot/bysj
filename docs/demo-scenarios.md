# A 阶段演示场景

启用 `demo` Profile 并设置 `DEMO_PASSWORD` 后，演示初始化器按稳定业务键幂等创建角色用户、三份表单和三条流程定义。默认不启用，不写入 Flyway。

三条流程的条件阈值分别为 `leaveDays > 3`、`deviceValue > 5000`、`participantCount > 100`。正式答辩前必须在真实 MySQL 环境运行边界集成测试，确认任务候选人、条件事实、多轮重提和历史版本隔离。

```powershell
$env:SPRING_PROFILES_ACTIVE='demo'
$env:DEMO_PASSWORD='仅本地临时密码'
```
