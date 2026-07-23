# 阶段九测试报告

- 后端编译：`mvn -q -DskipTests compile` 通过。
- 后端单元测试：`mvn -q test` 通过（现有测试集）。
- 前端测试与生产构建：沿用阶段六检查点命令 `npm run test -- --run`、`npm run build`。
- 集成测试入口：`deploy/run-integration-tests.ps1`（真实 MySQL/Redis；缺失依赖时失败，不静默跳过）。

模拟关键验收覆盖：条件求值复用、`>3`/`<3` 的 `==3` 未命中、`>5000` 与 `>=5000` 的重叠由验证器拒绝、阈值变更导致旧用例回归失败、退回重提从 START 重算，以及模拟路径不产生正式任务和通知。
