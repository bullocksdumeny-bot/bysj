# DeepSeek 网关接入

平台通过 `AiModelGateway` 调用兼容 OpenAI 格式的 DeepSeek Chat Completions 接口。默认 `AI_ENABLED=false`，未配置密钥时返回可诊断的不可用错误，人工表单、流程、运行引擎和沙盘不受影响。

当前请求使用 `POST {AI_BASE_URL}/chat/completions`、Bearer 鉴权、非流式 JSON 请求、`response_format: {"type":"json_object"}`、显式 `thinking.type=disabled`（可由 `AI_THINKING_ENABLED` 开启）和 `max_tokens`。模型默认 `deepseek-v4-flash`，可由环境变量覆盖。接口响应读取 `choices[0].message.content`、`finish_reason`、`usage` 和模型名；不会记录完整提示词、响应、Authorization 或 reasoning content。

配置项：`AI_ENABLED`、`AI_PROVIDER`、`AI_BASE_URL`、`AI_API_KEY`、`AI_MODEL`、`AI_CONNECT_TIMEOUT`、`AI_READ_TIMEOUT`、`AI_MAX_RETRIES`、`AI_RETRY_BASE_DELAY`、`AI_MAX_OUTPUT_TOKENS`、`AI_THINKING_ENABLED`、`AI_REAL_SMOKE_TEST`。

超时、429 和 500/502/503/504 在上限内重试，优先尊重 `Retry-After`；401/403/402/400/422 等明确错误不重试。响应为空、截断、内容过滤、非法 JSON 或非对象输出均 fail closed。Fake Gateway 继续用于本地和自动化测试。

运行 Stub 测试：`cd backend; mvn -q test`。真实冒烟测试必须显式设置 `AI_REAL_SMOKE_TEST=true`、`AI_ENABLED=true` 和 `AI_API_KEY`，默认CI不会产生外部调用或费用；没有密钥时报告“未执行”，不得声称真实联调通过。

AI接口权限：草稿和补丁预览要求 `workflow:design`；审查、测试生成和Debug要求 `workflow:review`。这些接口只返回建议或预览，不具备发布、删除、授权或修改已发布流程的权限。
