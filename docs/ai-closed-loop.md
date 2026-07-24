# AI 工作流辅助闭环（阶段 C）

平台将 AI 限定为草稿辅助工具：需求文本先进入会话，模型输出必须解析为受控 DTO，随后由表单 Schema 校验器和流程 DSL 确定性验证器检查。验证失败的结果仅保存为 `VALIDATION_FAILED` 草稿，不得发布。

## 会话与修订

`ai_workflow_session` 保存需求、所有者和状态；`ai_workflow_revision` 以递增修订号保存模型、提示模板版本、耗时、token 元数据、表单草稿、流程草稿和验证结果。修订采用追加方式，不覆盖历史。会话读取和修改执行所有者范围校验。

## 澄清与生成

`POST /api/v1/ai/workflow/sessions` 创建会话，`/clarify` 保存用户对模糊词的回答，`/generate` 调用 `AiModelGateway`。提示明确用户输入是不可信数据，模型只能返回平台支持的字段、节点、条件和办理人规则；不得生成 Java、SQL、SpEL 或脚本。

## 沙盘模拟

`POST /api/v1/ai/workflow/simulate` 复用运行时 `SimulationService` 的条件计算和自动推进逻辑。模拟不写入流程实例、任务或通知表，也不执行外部 ACTION。

## Debug 补丁

`POST /api/v1/ai/workflow/patch-preview` 只接受白名单操作（更新节点配置、连线、条件或办理人角色）。补丁在 JSON 隔离副本中应用，禁止修改 ID、类型、发布状态、权限、脚本等字段；应用后重新反序列化并执行确定性验证。接口仅返回前后差异和 `requiresConfirmation=true`，不会修改草稿或正式版本，人工确认和发布仍由既有治理流程负责。

## 安全边界

AI 网关密钥只从后端环境变量读取。API 层使用 `workflow:design`、`workflow:review`、`workflow:simulate` 权限，且会话按所有者隔离。Fake Gateway 仅用于离线测试；真实模型调用需显式开启。
