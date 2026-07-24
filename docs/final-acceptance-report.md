# 阶段十五最终验收报告

本报告只记录实际运行结果；未填写的实验数字代表尚未执行，不得用估算值替代。

## 论文实验数据

原始数据应保存为 `docs/experiments/requirements.jsonl`、`defects.jsonl`、`test-cases.jsonl`，计算脚本为 `deploy/measure-experiments.ps1`。每条记录保存匿名需求、人工参考 DSL、AI 原始输出、验证报告和人工修改次数。指标包括结构化有效率、字段/节点/连线/条件准确率、缺陷检出率、误报率、建议通过率及人工/AI耗时。

## 性能测试

使用真实环境记录机器配置、数据规模、并发数、p50/p95/p99、吞吐和错误率，覆盖申请提交、待办查询、节点流转、批量模拟和历史查询。没有实际运行的指标保持空白。

## 验收命令

```powershell
docker compose -f deploy/compose.yml config
cd backend; mvn verify
cd ../frontend; npm run test -- --run; npm run build
```

部署使用 JDK 17、固定 MySQL 镜像版本、Flyway 自动迁移和环境变量模板。生产环境必须提供 `DEMO_PASSWORD` 之外的正式账号初始化方式；未设置 `DEMO_PASSWORD` 时开发演示账号不会自动创建。

## 答辩演示

演示脚本按“设备借用需求→澄清高价值阈值→生成草稿→验证边界→AI解释/补丁预览→沙盘回归→审核发布→5000/5001路线→版本差异→统计建议”执行。补丁始终需要管理员确认，统计由 SQL 计算。

## 已知限制

真实 AI 供应商适配、完整三类业务种子、全量 Playwright 角色链路和真实性能数据仍需在部署环境完成后补录；当前仓库不伪造这些结果。
## 2026-07-24 evidence update

- Backend ordinary tests and `mvn verify`: passed.
- Real MySQL integration runner: 28 tests, 0 failures, 0 errors, 0 skipped; includes the AI closed-loop HTTP Accept path.
- Frontend Vitest: 12 tests passed; production build passed.
- Playwright: 1 Chromium smoke test passed. This is an AI-entry smoke test, not the complete multi-role equipment business chain.
- Compose configuration for production and isolated integration MySQL: parsed successfully.
- Explicit DeepSeek gateway and business-shaped leave-draft smoke: passed on 2026-07-24 with `AI_REAL_SMOKE_TEST=true`; the test checked required structured keys and form/process containers. No key, prompt, or model response was persisted.
- Reproducible experiment inputs are in `docs/experiments/requirements.jsonl`; no performance metrics are claimed until the service-backed runner is executed.

The remaining final-acceptance gaps are the full multi-role browser business chain, a real DeepSeek business-level golden-path artifact, and populated performance/AI evaluation result files. These are intentionally not represented as completed results.
