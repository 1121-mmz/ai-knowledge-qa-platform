# 业务流程记录（business-flow-record）

> 对应 MVVM / JavaWeb / Docker 三门课考查方案同名提交物。
> 记录主流程、异常流程、统计的**页面操作记录与截图位置 / 测试数据与结果**。
> 数据来自 `docs/evidence/全链路实测记录.md` 与 `docs/测试记录.md`（隔离库 `ai_kb_qa_verify`，2026-12-13）。

## 1. 主流程：文档入库 → 审核发布 → RAG 问答 → 反馈

### 页面操作序列（MVVM 视角）

1. 用 KB_ADMIN 登录 → 工作台 → 「上传文档」(`/documents/upload`)。
2. 选择 PDF/TXT/MD（≤20MB），填知识库、分类、标签 → 提交。
3. 系统解析正文、按 800 字符 / 100 重叠分块，写入 document + document_chunk，状态进入 `PENDING_REVIEW(4)`。
4. 到「审核中心」(`/review`) 查看待审核列表 → 点「通过」→ 状态 `PUBLISHED(1)`，写入 operation_log。
5. 审核通过后文档进入 ChromaDB 向量索引。
6. 用 USER 登录 → 「智能问答」(`/chat`) → 选知识库 → 提问。
7. 系统按 kb_id 检索 Top-3 分块，构造有依据提示词，返回回答 + 引用列表。
8. 用户对回答评分（1~5）与评论 → 反馈落库。

### 测试数据与结果（JavaWeb 视角）

- 环境：MySQL 8.0.27 端口 3307，隔离库 `ai_kb_qa_verify`，Java 21.0.13，Spring Boot 3.3.5，Ollama qwen:4b + nomic-embed-text，ChromaDB 1.5.9。
- 验收命令：`.\scripts\verify_a.ps1 -MySqlUser root -MySqlPort 3307 -RagEnabled -Force`
- 输出：`VERIFY_A_PASS`
  - 三角色登录：PASS
  - 上传 → 提交审核 → 审核发布：PASS
  - RAG 真实模型有依据回答与引用：PASS
  - 反馈与统计：PASS
- 真实提问："自动验收入库文档中，知识库主流程包括哪些步骤？"
- 真实回答："知识库验收文档中，知识库主流程包括上传、审核发布、提问、回答和反馈。"，`grounded=true`，引用非空。
- 截图位置：`docs/evidence/全链路实测记录.md`、`frontend/dist`（构建产物）、报告相应章节插图。

## 2. 异常流程

| 场景 | 操作 | 预期与实际结果 |
|---|---|---|
| 非法状态流转 | 直接审核草稿文档（跳过提交） | 返回 409 业务码，状态不变（状态机拒绝） |
| 解析失败 | 上传损坏/空文本文件 | 状态进入 `FAILED(3)`，上传人可点「重试」回到待审核 |
| 无依据拒答 | 提问知识库中不存在的内容 | `grounded=false`，回答"知识库中暂未找到可支撑回答的内容，建议转人工处理"，生成 `TRANSFER_MANUAL` 记录 |
| 重复反馈 | 同一用户重复评价同一消息 | 返回 409 |
| 水平越权 | USER 改 URL 里的会话 ID 访问他人会话 | 返回 403（资源所有权校验） |
| 角色越权 | USER 调 `/api/users` | 返回 403（`@RequireRole`） |
| Token 失效 | 无 Token / 过期 Token 访问受保护接口 | 401，前端跳登录 |

## 3. 统计指标

- 文档状态分布（草稿/处理中/待审核/已发布/已归档/失败 各多少）
- 提问量（按日聚合趋势）
- 命中率 = 有引用回答 / 总提问
- 拒答率 = 拒答数 / 总提问
- 验证：统计接口返回成功，见 `docs/evidence/全链路实测记录.md` 与 `docs/测试记录.md`。

## 4. 截图与证据索引

| 内容 | 位置 |
|---|---|
| 全链路验收输出 | `docs/evidence/全链路实测记录.md` |
| 构建与单元测试 | `docs/测试记录.md` |
| EXPLAIN 优化前后 | `docs/evidence/EXPLAIN_实测对比.md` |
| 事务与并发复现 | `docs/evidence/事务与并发_实测记录.md` |
| 接口文档 | Knife4j（`/v3/api-docs` 返回 200） |
| 前端页面截图 | 课程设计报告插图、`frontend/` 运行界面 |

> 说明：受答辩现场环境限制，部分截图需在演示机补采；本文档记录的是 2026-12-13 隔离库实测的真实结果，未编造。
