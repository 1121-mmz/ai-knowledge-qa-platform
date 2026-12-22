# AI 智能知识库问答平台

课程综合项目，采用 Spring Boot 3、Vue 3、MySQL 8、FastAPI RAG、ChromaDB 与 Ollama
实现一套带权限、审核、事务、日志和引用闭环的知识库问答平台。

平台不是单纯的聊天页面。文档必须经过处理、人工审核和发布后才能进入向量索引；普通用户
只能访问已发布内容；无依据问题会拒答并生成转人工记录。

## 项目结构

```text
.
├─ backend/          Spring Boot 3 / Java 21 后端
├─ frontend/         Vue 3 / Vite 前端
├─ rag-service/      FastAPI RAG 服务
├─ sql/              15 表数据库、索引、事务、运维脚本与后端增量补丁
├─ docs/             接口、测试、数据库说明、验收与分工材料
├─ scripts/          一键验收和 RAG 环境脚本
├─ postman/          后端接口测试集合
├─ report-source/    课程报告生成脚本与图片
├─ ppt-sources/      答辩 PPT 的源材料
└─ docker/           Docker 编排配套文件（nginx 配置、初始化与模型拉取脚本）
```

根目录的 `compose.yaml` 与各服务下的 `Dockerfile` 构成一键容器化部署方案。

根目录同时包含最终答辩 PPT、AI 项目课程报告，以及 Java Web、Docker 课程报告。

## 技术栈

- Java 21、Spring Boot 3.3.5、MyBatis-Plus、Maven
- MySQL 8.0、InnoDB、utf8mb4
- Vue 3、Vite、Vue Router
- JWT、BCrypt、拦截器角色校验与资源归属校验
- FastAPI、ChromaDB、Ollama、`qwen:4b`、`nomic-embed-text`
- Knife4j / OpenAPI 3、Apache PDFBox

## 数据库初始化

数据库名称为 `ai_kb_qa`，共 15 张业务表。基础结构与索引位于 `sql/`，后端工作流增量补丁
位于 `sql/06_backend_workflow_patch.sql`，演示数据位于 `sql/07_backend_seed.sql`。

```powershell
mysql -uroot -p --default-character-set=utf8mb4 < sql/01_schema.sql
mysql -uroot -p --default-character-set=utf8mb4 < sql/02_indexes.sql
mysql -uroot -p --default-character-set=utf8mb4 < sql/06_backend_workflow_patch.sql
mysql -uroot -p --default-character-set=utf8mb4 < sql/07_backend_seed.sql
```

## 启动后端

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-21"
$env:DB_URL = "jdbc:mysql://127.0.0.1:3306/ai_kb_qa?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USER = "root"
$env:DB_PASSWORD = "你的本机数据库密码"
$env:JWT_SECRET = "至少32字节的随机字符串"
$env:RAG_BASE_URL = "http://127.0.0.1:8000"
$env:RAG_ENABLED = "true"

cd backend
mvn test
mvn package
java -jar target/ai-kb-qa-backend-1.0.0.jar
```

接口文档：`http://127.0.0.1:8080/doc.html`  
健康检查：`http://127.0.0.1:8080/api/health`

## 启动前端

```powershell
cd frontend
npm ci
npm run dev -- --host 127.0.0.1 --port 5173
```

访问 `http://127.0.0.1:5173/`。

## 启动 RAG 服务

```powershell
cd rag-service
pip install -r requirements.txt
ollama pull qwen:4b
ollama pull nomic-embed-text
uvicorn main:app --host 127.0.0.1 --port 8000
```

RAG 服务提供以下接口：

- `POST /chat/ask`：返回回答、`grounded` 标记与引用列表。
- `POST /upload`：接收文档、`doc_id`、`kb_id` 和标题。
- `DELETE /doc/delete?doc_id=...`：按文档清理向量。
- `GET /health`：服务健康检查。

## 演示账号

| 角色 | 用户名 | 密码 |
|---|---|---|
| 系统管理员 | `admin_demo` | `Admin@123` |
| 知识库管理员 | `kbadmin_demo` | `KbAdmin@123` |
| 普通用户 | `user_demo` | `User@123` |

以上仅为课程演示账号，不用于生产环境。

## Docker 一键启动（推荐）

无需本机安装 JDK、Node、MySQL、Ollama，一条命令拉起全部服务：

```bash
cp .env.example .env          # 按需修改密码与端口
docker compose up -d --build  # 首次会拉取模型，约 2.5GB，请耐心等待
```

启动后访问 <http://localhost:5173>，后端接口 <http://localhost:8080/api/health>。
查看状态：`docker compose ps`（全部 healthy 即就绪）。完整说明见 `docs/Docker部署说明.md`。

## 一键验收

验收脚本会创建隔离库 `ai_kb_qa_verify`，不修改现有 `ai_kb_qa` 数据库。

```powershell
.\scripts\verify_a.ps1 -MySqlUser root -MySqlPassword "你的测试库密码" -Force
```

真实 RAG 验收需要同时启动 Ollama 与 ChromaDB：

```powershell
.\scripts\verify_a.ps1 -MySqlUser root -MySqlPassword "你的测试库密码" -RagEnabled -Force
```

预期最后输出 `VERIFY_A_PASS`。

## 已验证

- Java 21 构建成功，6 个单元测试全部通过。
- OpenAPI、Knife4j 和健康检查可访问。
- 未登录请求返回 401，越权请求返回 403。
- 三角色登录、文档上传、审核发布、问答、反馈和统计链路通过。
- 真实 RAG 返回 `grounded=true` 与引用。
- 无依据问题返回拒答并生成转人工记录。
- 前端构建成功，1440、1024、768、390、320 宽度无页面级横向溢出。

详细验收记录见 `docs/evidence/全链路实测记录.md` 与 `docs/JavaWeb验收对照表.md`。

## 交付材料

- `AI智能知识库问答平台-答辩PPT.pptx`
- `AI智能知识库问答平台-课程设计报告.docx`
- `AI智能知识库问答平台-课程设计报告.pdf`
- `Java Web后端开发技术-课程设计报告.docx`
- `Docker云容器与管理技术-课程设计报告.docx`
