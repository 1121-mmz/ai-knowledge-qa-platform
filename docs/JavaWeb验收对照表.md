# JavaWeb 课程要求与交付对照

| 课程要求 | 当前交付 | 状态 |
|---|---|---|
| Java 21 / Spring Boot 3 / Maven | `backend/pom.xml`、Java 21 编译通过 | 已验证 |
| MyBatis-Plus + MySQL 8 | Mapper、XML 动态 SQL、15 表 schema | 已在 MySQL 8.0.27 隔离库验证 |
| JWT + BCrypt | `JwtService`、`JwtAuthInterceptor`、BCryptPasswordEncoder | 三角色登录已验证 |
| Knife4j 文档 | `OpenApiConfig`、`/doc.html` | 已验证可访问 |
| 至少 6 张表、三角色 | 乙的 15 表，ADMIN/KB_ADMIN/USER | schema 已具备 |
| schema + seed | 乙的 01 schema + 本目录 06 补丁、07 seed | 空库执行成功 |
| Controller / Service / Mapper 分层 | 104 个 Java 源文件，按包分层 | 已验证编译 |
| Entity / DTO / VO / 统一 Result | `entity`、`dto`、`vo`、`common/Result` | 已完成 |
| 配置外置 | `application.yml` 使用环境变量 | 已完成 |
| `/api/health` | `HealthController` | 已验证 200 |
| 不少于 25 个 REST 接口 | OpenAPI 当前 40+ 接口 | 已验证 OpenAPI |
| 三角色接口限制 | `@RequireRole` 与 `RoleInterceptor` | 已实现 |
| 防水平越权 | 会话/文档/反馈均校验资源归属 | 普通用户越权返回 403 |
| 至少 5 个状态 | 草稿、处理中、待审核、已发布、已归档 | 已实现 |
| 非法状态拒绝 | `DocumentStateMachine` + 409 业务码 | 单元测试通过 |
| 状态日志 | `operation_log` + `OperationLogService` | 已实现 |
| 事务 | 上传文档/分块、删除会话、问答落库 | 已实现 |
| 多表关联查询 | `DocumentMapper.xml` 返回 DocumentVO | 已实现 |
| 多条件分页 | 文档动态 SQL + MyBatis-Plus 分页 | 已实现 |
| 聚合统计 | 命中率、拒答率、状态分布、每日趋势 | 已实现 |
| `@Valid` 参数校验 | DTO 注解 + 全局异常处理 | 已实现 |
| 全局异常 | `GlobalExceptionHandler` | 已验证 401/启动 |
| 日志不打印密码/Token | 业务日志不含敏感字段 | 已检查 |
| Maven package / java -jar | 可执行 JAR 已生成 | 已验证 |
| Postman/Apifox 集合 | `postman/ai-kb-qa-backend.postman_collection.json` | JSON 校验通过，15 个请求 |
| 主流程、异常、越权测试 | `scripts/verify_a.ps1` 自动执行 | `VERIFY_A_PASS` |
| 真实 RAG | Ollama qwen:4b + nomic-embed-text + ChromaDB | 有依据回答与引用返回通过 |
| Git 每人提交 | 当前未提交，按用户要求 | 待团队提交阶段 |
| 贡献表 / AI 使用说明 | `docs/contribution-table.md`、`docs/ai-usage-statement.md` | 待补真实信息 |

## 最终验收命令

拿到 MySQL 测试账号后，在 PowerShell 中执行：

```powershell
cd "C:\Users\王瀚\Desktop\丁玺润答辩"
.\scripts\verify_a.ps1 -MySqlUser root -MySqlPassword "你的测试库密码" -Force
```

脚本会：

1. 重建隔离验收库 `ai_kb_qa_verify`，不修改团队现有 `ai_kb_qa` 数据库。
2. 执行乙的 schema、索引、本目录补丁和种子数据。
3. 启动后端。
4. 验证三角色登录。
5. 验证普通用户访问管理员接口返回 403。
6. 验证会话、无依据拒答、转人工、反馈和统计。
7. 验证文档上传、提交审核和审核发布。
8. 输出 `VERIFY_A_PASS`。

加 `-RagEnabled` 时会启用真实 RAG 调用，但需要先启动 Ollama 和 ChromaDB。
