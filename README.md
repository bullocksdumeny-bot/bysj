# 基于大语言模型辅助建模与验证的校园事务工作流平台

阶段一建立模块化单体项目骨架、领域边界和可运行开发环境。当前不包含身份认证、表单设计、流程设计或运行时业务实现。

## 环境要求

- Java 17
- Maven 3.9+
- Node.js 22+ 与 npm 10+
- Docker Desktop（含 Docker Compose）

## 目录

```text
backend/   Spring Boot 模块化单体
frontend/  Vue 3 管理端与学生端骨架
docs/      架构与设计文档
deploy/    Docker Compose
```

领域边界和设计态、运行态、治理态说明见 [docs/architecture.md](docs/architecture.md)。

## 启动

1. 复制根目录 `.env.example` 为 `.env`，修改本地数据库密码。`.env` 已被 Git 忽略。
2. 启动 MySQL 与 Redis：

```bash
docker compose --env-file .env -f deploy/compose.yml up -d
```

3. 启动后端：

```bash
cd backend
mvn spring-boot:run
```

4. 启动前端：

```bash
cd frontend
npm install
npm run dev
```

访问地址：

- 前端登录页：<http://localhost:5173/login>
- 管理端空路由：<http://localhost:5173/admin>
- 学生端空路由：<http://localhost:5173/student>
- 统一健康接口：<http://localhost:8080/api/v1/health>
- Actuator 健康接口：<http://localhost:8080/actuator/health>

也可以构建并启动完整应用：

```bash
docker compose --env-file .env -f deploy/compose.yml --profile application up -d --build
```

## 测试与构建

```bash
cd backend
mvn test
mvn package
```

## AI 辅助建模闭环

管理端 AI 页面通过后端 API 创建会话、保存澄清、生成结构化草稿，随后运行确定性验证、边界测试套件和无副作用沙盘。只有回归状态为 `REGRESSION_PASSED` 时，具备 `workflow:design` 权限的用户才能接受草稿；接受只创建未发布的可编辑表单/流程草稿，不会发布正式版本。AI Key 只从后端环境变量读取。

真实 MySQL 集成验收：

```powershell
./deploy/run-integration-tests.ps1 -StartDatabase -StopAfter
```

AI 真实供应商冒烟必须显式设置 `AI_REAL_SMOKE_TEST=true` 和 `AI_ENABLED=true`；没有 Key 时该测试明确不执行，不得将 Fake Gateway 结果当作真实模型结果。

```bash
cd frontend
npm install
npm run test
npm run build
```

校验 Compose：

```bash
docker compose --env-file .env.example -f deploy/compose.yml config
```

## 停止

停止完整应用和依赖，但保留数据库卷：

```bash
docker compose --env-file .env -f deploy/compose.yml --profile application down
```

如需同时删除本地开发数据卷，明确确认数据不再需要后执行：

```bash
docker compose --env-file .env -f deploy/compose.yml --profile application down -v
```

## 配置与安全

Spring 配置按 `dev`、`test`、`prod` 分层。配置模板位于根目录、`backend/` 与 `frontend/` 的 `.env.example`。真实密码和未来的 AI API Key 只能通过后端环境或安全配置注入，禁止写入前端、数据库明文、日志或 Git。

## 开发环境演示账号

以下账号仅在 Spring `dev` Profile 且显式设置 `DEMO_PASSWORD` 时初始化，密码不在仓库中提供：

- `admin`：系统管理员，拥有当前全部身份与审计权限。
- `leader`：计算机学院负责人。
- `student`：计算机学院演示学生。

这些账号和密码只用于本地开发，生产环境不会创建。首次登录后如继续使用共享开发库，应通过用户管理修改密码。JWT 签名密钥通过后端环境变量 `JWT_SECRET` 注入；开发环境未设置时会在每次启动时生成临时密钥，生产环境必须配置至少 32 字节的密钥。

## 动态表单

管理员使用“动态表单”页面创建草稿、配置字段和实时预览。草稿发布后生成不可变版本；后续设计会从当前发布版本创建新草稿，旧版本和引用它的实例保持不变。学生从学生端查看已发布表单并提交申请。

支持的字段类型包括文本、多行文本、数字、选择、单选、多选、日期、日期时间、文件、用户选择和部门选择。前后端共享 [验证契约](contracts/form-validation-cases.json)，但后端校验结果始终是最终依据。

上传文件默认写入 `FORM_FILE_STORAGE` 指定的后端本地目录，默认单文件上限 10 MiB。系统同时校验文件名、扩展名、声明 MIME、内容签名、字段级允许类型和字段级大小；生产部署应将该目录挂载到受控持久化存储，并配合病毒扫描和生命周期策略。

## 流程设计

管理端“流程设计”页面提供 DAG 画布，可拖入、移动和删除节点，创建或删除连线，配置办理人、时限与结构化字段条件，并支持草稿保存、复制、预览和 JSON 导入导出。阶段四只处理设计态定义，不生成流程实例或任务。DSL 规范见 [docs/process-dsl.md](docs/process-dsl.md)。

阶段五增加完全不依赖 AI 的确定性流程验证器。验证报告聚合图结构、办理人绑定和条件区间
问题，并支持在画布上定位、高亮节点或连线以及导出 JSON。正式发布必须为零 ERROR；
WARNING 允许具备复核权限的管理员明确确认后继续。发布定义被冻结，本阶段仍不创建流程
实例、运行任务或执行节点。

阶段六增加确定性工作流运行引擎。发布产生不可变 `ProcessVersion` 快照，学生从已发布事务
提交动态表单，系统自动经过 START、CONDITION 和 CC，到人工节点生成待办，并支持审批同意、
驳回、退回修改和人工办理完成。实例始终绑定创建时的流程与表单版本，完整设计见
[docs/workflow-runtime.md](docs/workflow-runtime.md)。

阶段七增加任务中心、转办/委托/催办、无候选人异常状态、自然时间节点时限以及数据库通知 outbox；
设计和可靠性边界见 [docs/task-center.md](docs/task-center.md)。

阶段八增加流程版本发布治理、审核隔离、停用和结构化版本差异，见
[docs/release-governance.md](docs/release-governance.md)。

真实 MySQL 集成测试默认不随普通单测连接外部服务。启动 Compose 依赖后可显式运行：

完整测试分层、报告目录和缺少数据库时的失败行为见 [docs/testing.md](docs/testing.md)。推荐使用集成脚本：

```powershell
$env:TEST_DB_URL='jdbc:mysql://localhost:3306/campus_workflow?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false'
$env:TEST_DB_USERNAME='campus'
$env:TEST_DB_PASSWORD='<set-a-local-test-password>'
$env:TEST_MYSQL_ADMIN_URL='jdbc:mysql://localhost:3306/'
$env:TEST_MYSQL_ADMIN_USERNAME='root'
$env:TEST_MYSQL_ADMIN_PASSWORD='<set-a-local-admin-password>'
./deploy/run-integration-tests.ps1
```

该脚本会启动 Compose 的 MySQL/Redis，并在缺少任一数据库变量时直接失败。

也可在依赖已启动时手工运行：

```powershell
$env:RUN_EXTERNAL_INTEGRATION='true'
$env:TEST_DB_URL='jdbc:mysql://localhost:3306/campus_workflow?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false'
$env:TEST_DB_USERNAME='campus'
$env:TEST_DB_PASSWORD='<set-a-local-test-password>'
$env:JWT_SECRET='local-integration-secret-at-least-32-bytes'
mvn -f backend/pom.xml "-Dtest=MinimalLeaveWorkflowIntegrationTest" test
```
