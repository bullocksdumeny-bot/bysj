# 最终验收记录

## 当前真实证据

- JDK：17
- 数据库：隔离 MySQL 8.0.42（`deploy/compose.integration.yml`）
- 后端真实 MySQL 集成测试：27 项，0 失败、0 错误、0 跳过
- 前端 Vitest：12 项通过
- 前端生产构建：通过
- DeepSeek Gateway 冒烟：已在显式开启和本地环境变量存在时执行，未记录密钥、Authorization 或原始响应

## AI 黄金链路

会话创建和澄清答案持久化后，Fake Gateway 输出受控 FormSchema/Process DSL；服务使用正式表单和流程验证器，错误不会进入可接受状态。流程条件生成边界用例，批量执行复用 `SimulationService`，结果保存到 `ai_test_suite`、`ai_test_case`、`ai_test_run` 和 `ai_test_result`。Accept 通过 owner、权限、状态和乐观锁检查，只创建 DRAFT 表单/流程定义，不发布、不修改已发布快照。

## 尚需单独执行的验收

浏览器端完整多角色链路、真实性能实验和论文 AI 对比实验需要在具备浏览器运行时及独立实验环境后执行；当前未用伪造数据替代这些结果。
