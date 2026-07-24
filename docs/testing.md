# 测试基线

## 分层

- **Unit**：后端 `*Test`（不含 `*IntegrationTest`），验证领域服务、校验器和安全组件；报告在 `backend/target/surefire-reports`。
- **Integration**：后端 `*IntegrationTest`，使用真实 MySQL/Redis 和 Flyway；必须通过 `deploy/run-integration-tests.ps1` 或 `mvn -Pintegration test` 运行。
- **Frontend**：Vitest，运行 `cd frontend; npm test`；构建运行 `npm run build`。
- **End-to-end**：Playwright 入口预留为 `frontend/e2e`，当前阶段无 Playwright 用例，不伪造通过结果。

普通 `mvn -B verify` 只运行单元测试，不要求外部数据库。集成脚本在启动前强制检查六个数据库环境变量；缺少数据库配置会立即失败，不能静默跳过。

## 集成运行

PowerShell：

```powershell
$env:MYSQL_PORT='3306' # 本机 3306 被占用时改为 13306，并同步修改 TEST_* URL
$env:TEST_DB_URL='jdbc:mysql://localhost:3306/campus_workflow?...'
$env:TEST_DB_USERNAME='campus'
$env:TEST_DB_PASSWORD='<set-a-local-test-password>'
$env:TEST_MYSQL_ADMIN_URL='jdbc:mysql://localhost:3306/'
$env:TEST_MYSQL_ADMIN_USERNAME='root'
$env:TEST_MYSQL_ADMIN_PASSWORD='<set-a-local-admin-password>'
./deploy/run-integration-tests.ps1
```

脚本默认使用独立的 `campus-workflow-integration` Compose project/volume，避免开发机已有其他
MySQL 镜像版本的数据卷影响 MySQL 8.0.42 测试；它保留 Compose MySQL 方案，适用于本机
Testcontainers 不兼容的情况。运行后统一报告目录为
`backend/target/surefire-reports`；前端 Vitest 输出在终端，生产构建产物位于 `frontend/dist`（均被 `.gitignore` 排除）。

## 版本决定

- 构建和 Docker 均固定 JDK 17。
- Compose 固定 `mysql:8.0.42`，与项目要求的 MySQL 8.0 口径一致。
- Flyway 使用 Spring Boot 管理的版本，不为消除提示盲目升级。真实验证使用 MySQL 8.0.42；此前 MySQL 8.4 可运行但会出现 Flyway“未验证”警告，因此不作为生产组合。
- 前端路由已全部使用动态 import 完成懒加载。本阶段记录 bundle 约 1.1 MB，并保留 Vite 分包警告；暂不做大规模拆包重构。
