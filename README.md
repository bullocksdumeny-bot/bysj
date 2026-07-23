# 基于大语言模型辅助建模与验证的校园事务工作流平台

阶段一建立模块化单体项目骨架、领域边界和可运行开发环境。当前不包含身份认证、表单设计、流程设计或运行时业务实现。

## 环境要求

- Java 21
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

