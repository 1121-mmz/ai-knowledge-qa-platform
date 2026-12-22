# Docker 一键部署说明

本文档对应《Docker云容器与管理技术》课程设计报告中"后续工作"提出的容器化目标：

> 将 Spring Boot、MySQL、FastAPI、Ollama 和 ChromaDB 编排为一键启动的 Compose 环境，并完成 Docker 多阶段构建。

现已落地，全部配置位于项目根目录。

## 1. 容器化架构

整个平台拆为 6 个容器，通过 `kbqa-net` 网桥互通：

| 服务 | 镜像 | 宿主机端口 | 说明 |
|---|---|---|---|
| mysql | `mysql:8.0` | 3307 | MySQL 8，首次启动自动建表并灌入种子数据 |
| ollama | `ollama/ollama` | 11434 | 本地大模型服务，运行 `qwen:4b` 与 `nomic-embed-text` |
| ollama-init | `ollama/ollama` | — | 一次性任务，预拉取两个模型后自动退出 |
| rag-service | 本地构建 | 8000 | FastAPI RAG 服务，ChromaDB 向量检索 |
| backend | 本地构建 | 8080 | Spring Boot 3 后端 |
| frontend | 本地构建 | 5173 | Vue 3 静态资源 + nginx 反向代理 |

访问入口：<http://localhost:5173>

## 2. 多阶段构建

三个业务镜像均采用多阶段构建，构建产物与运行环境分离：

- **backend**：`maven:3.9-eclipse-temurin-21` 编译打包 → `eclipse-temurin:21-jre-jammy` 运行，仅保留 JRE 与 jar，容器内置 curl 健康检查探针。
- **frontend**：`node:22-alpine` 执行 `npm ci && npm run build` → `nginx:1.27-alpine` 托管静态文件，体积从数百 MB 降到几十 MB。
- **rag-service**：`python:3.11-slim`，依赖分层安装以利用构建缓存。

依赖清单单独 COPY 先于源码，源码未变更时可命中 Docker 层缓存，显著加速重复构建。

## 3. 前置要求

- Docker Engine 20.10+ 且安装 Docker Compose v2（命令为 `docker compose`，带空格）。
- 磁盘空闲空间建议 ≥ 10GB（首次拉取 `qwen:4b` 约 2.5GB、`nomic-embed-text` 约 270MB，加上基础镜像）。
- 内存建议 ≥ 8GB（Ollama 加载 4B 模型需要一定内存）。

## 4. 启动步骤

### 4.1 准备环境变量

```bash
cp .env.example .env
```

按需修改 `.env` 中的密码、JWT 密钥和端口映射。若使用默认值可跳过。

### 4.2 一键构建并启动

```bash
docker compose up -d --build
```

首次启动流程：

1. MySQL 数据卷为空 → 执行 `00-init.sh`，依次导入 `01_schema.sql`（15 表）、`02_indexes.sql`（索引）、`06_backend_workflow_patch.sql`（状态补丁）、`07_backend_seed.sql`（种子数据）。
2. Ollama 启动后 `ollama-init` 拉取两个模型，完成后容器退出（`service_completed_successfully`）。
3. RAG 服务等待模型就绪后启动。
4. 后端等待 MySQL 与 RAG 健康后启动。
5. 前端等待后端健康后启动。

> 首次拉模型耗时较长，可用 `docker compose logs -f ollama-init` 观察进度。

### 4.3 验证

```bash
# 查看各容器状态（健康检查全部 healthy）
docker compose ps

# 后端健康检查
curl http://localhost:8080/api/health

# RAG 健康检查
curl http://localhost:8000/health

# 浏览器打开前端
# http://localhost:5173
```

演示账号（与 README 一致）：

| 角色 | 用户名 | 密码 |
|---|---|---|
| 系统管理员 | admin_demo | Admin@123 |
| 知识库管理员 | kbadmin_demo | KbAdmin@123 |
| 普通用户 | user_demo | User@123 |

## 5. 数据持久化

使用命名卷持久化，容器重建不丢数据：

- `mysql_data`：数据库文件
- `ollama_data`：已下载的模型
- `rag_chroma`：ChromaDB 向量库
- `rag_upload`：RAG 上传文档
- `backend_uploads`：后端上传文件

前端会话记录位于 `docker/rag-data/sessions.json`（绑定挂载）。

完全重置（会删除所有数据）：

```bash
docker compose down -v
docker compose up -d --build
```

## 6. 常用运维命令

```bash
# 查看日志
docker compose logs -f backend
docker compose logs -f rag-service

# 重启单个服务
docker compose restart backend

# 进入容器
docker compose exec mysql mysql -uroot -p
docker compose exec backend sh

# 停止（保留数据卷）
docker compose down

# 重新构建某个镜像
docker compose up -d --build frontend
```

## 7. 设计说明与取舍

- **同源反向代理**：后端 CORS 仅放行 `localhost`/`127.0.0.1`。为支持任意主机访问，前端 API 采用同源相对路径 `/api`，由 nginx 反向代理到后端，前端构建产物不含硬编码后端地址。nginx 配置同时关闭 `/api/` 的响应缓冲以支撑 SSE 流式回答。
- **模型预拉取独立成任务**：Ollama 官方镜像不会自动拉模型，单独用 `ollama-init` 服务拉取依赖模型，RAG 服务通过 `service_completed_successfully` 条件等待，避免启动竞态。
- **初始化脚本解耦**：不把 100 万级数据生成脚本纳入启动流程，避免首次启动过久；如需压测数据，可在启动后手动导入 `sql/03_generate_data.sql`。
- **健康检查**：MySQL 用 `mysqladmin ping`，Ollama 用 `ollama list`，RAG 用 `/health` 端点，后端用 `/api/health`（含数据库与 RAG 连通性），前端用首页探测。compose 通过 `depends_on: condition: service_healthy` 实现有序启动。
- **端口可配置**：所有宿主机端口通过 `.env` 变量注入，避免与本机已占用端口冲突。

## 8. 常见问题

- **OCI runtime / CRLF 报错**：若在 Windows 上出现脚本 `pull-models.sh`、`00-init.sh` 因换行符执行失败，请确保文件为 LF 换行（Git 可设置 `core.autocrlf input`）。
- **Ollama 拉取模型超时**：国内网络可配置镜像加速，或提前手动 `docker compose exec ollama ollama pull qwen:4b`。
- **后端连不上数据库**：确认 `DB_URL` 使用容器服务名 `mysql:3306`（而非 `127.0.0.1`），且 MySQL 健康检查已通过。
- **端口被占用**：修改 `.env` 中对应 `*_HOST_PORT` 后重启。
