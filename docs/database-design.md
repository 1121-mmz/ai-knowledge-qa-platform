# 数据库设计说明（database-design）

> 对应 JavaWeb / Docker 考查方案「提交物」中的 `docs/database-design.md`：ER 图、表结构、索引说明。
> 完整设计细节另见 `docs/ER_DIAGRAM.md`、`docs/TRANSACTION.md`、`docs/数据库设计说明.md`（交付物清单）。

## 1. 概述

数据库 `ai_kb_qa`，MySQL 8.0.27 / InnoDB / utf8mb4_0900_ai_ci，共 **15 张表 / 4 个域**（考核基线要求 ≥6 张）：

| 数据域 | 表 | 作用 |
|---|---|---|
| 用户角色 | `sys_user`、`sys_role`、`sys_user_role` | 账号、角色、授权关系（满足 3 类角色） |
| 知识库 | `knowledge_base`、`category`、`tag`、`document`、`document_chunk`、`document_tag` | 知识库、分类、标签、文档、分块、文档标签关联 |
| 问答 | `chat_session`、`chat_message`、`qa_pair` | 会话、消息、标准问答对 |
| 辅助 | `favorite`、`feedback`、`operation_log` | 收藏、反馈、操作日志 |

## 2. ER 关系（文字版，完整图见 docs/ER_DIAGRAM.md）

```
sys_user ──< sys_user_role >── sys_role
sys_user ──< knowledge_base ──< category(自引用 parent_id)
knowledge_base ──< document ──< document_chunk
document ──< document_tag >── tag
sys_user ──< favorite >── document
sys_user ──< feedback >── chat_message
sys_user ──< chat_session ──< chat_message
knowledge_base ──< qa_pair >── document
sys_user ──< operation_log
```
（`──<` 表示一对多，`><` 表示多对多经中间表）

## 3. 主键与外键策略

- **主键分层**：字典/配置/关联小表用**自增 BIGINT**（顺序写、索引紧凑）；文档、分块、会话、消息、日志、问答对等流水大表用**应用层雪花 ID（BIGINT UNSIGNED）**（全局唯一、趋势递增、不暴露业务量、支持分库分表）。全部 BIGINT，不用 UUID（避免 16 字节聚簇索引导致二级索引膨胀与随机写页分裂）。
- **外键分层**：用户角色、文档标签、收藏、反馈、分类等小表用**物理外键 + 级联**；消息、日志、分块、文档等大表用**逻辑外键**（字段+索引，不建 FK）——避免大批量导入逐行校验、跨库无法建外键、级联删除产生大事务。完整性由应用层 + 事务保证。

## 4. 关键表结构

| 表 | 关键字段与约束 |
|---|---|
| `document` | `doc_id`(雪花 PK)、`kb_id`、`title`、`content`(LONGTEXT)、`status`(0~5)、`chunk_count`(冗余计数)、`deleted`(软删)。CHECK 约束状态与删除标记 |
| `document_chunk` | `chunk_id`(雪花 PK)、`doc_id`、`kb_id`(冗余)、`chunk_index`、`content`、`vector_id`(向量库映射)。UNIQUE(doc_id, chunk_index) |
| `chat_message` | `message_id`(雪花 PK)、`session_id`、`role`(user/assistant/system CHECK)、`content`、`ref_doc_ids`(反范式冗余引用) |
| `qa_pair` | `qa_id`(雪花 PK)、`kb_id`、`question`、`answer`、`hit_count`(热度) |
| `operation_log` | `log_id`(雪花 PK)、`user_id`、`operation`、`target_type`、`created_at` |
| `feedback` | `feedback_id`(自增 PK)、`rating`(CHECK 1~5)、`message_id` |

反范式设计：`document.chunk_count` 免 COUNT、`document_chunk.kb_id` 免 JOIN、`chat_message.ref_doc_ids` 冗余引用——空间换读性能，写时靠事务维护一致性。

## 5. 索引设计（4 类核心查询，详见 02_indexes.sql 与 EXPLAIN 实测）

| 查询 | 索引 | 效果（真机实测） |
|---|---|---|
| 按会话拉消息 | `idx_msg_session_time(session_id, created_at DESC)` | type: ALL→**ref**，rows 20000→**200**，filesort 消失 |
| 按用户查会话 | `idx_session_user_time(user_id, status, updated_at DESC)` | type: ALL→**ref**，rows 100→25 |
| 关键词搜文档 | 全文索引 `ft_doc_title_content`(ngram) + `idx_doc_kb_title` | LIKE '%x%' 全表扫描 → **fulltext**，rows=1 |
| 按时间统计 | `idx_log_created_at(created_at)` | type: ALL→**range**，列裸写+范围才生效 |
| 文档状态工作流 | `idx_doc_workflow(kb_id, status, deleted, created_at)`（由 06 补丁创建） | 审核列表与状态统计 |

深分页：`WHERE message_id < :lastId ORDER BY message_id DESC LIMIT 10` 走主键 range，EXPLAIN ANALYZE 实测 8.05ms → 0.028ms（快约 287 倍）。

> 索引失效场景与规避：列上用函数（DATE(col)）、LIKE 前置 %、隐式类型转换、复合索引不满足最左前缀——项目中均已改写规避，实测对比见 `docs/evidence/EXPLAIN_实测对比.md`。

## 6. 事务与并发

- 上传文档（document + chunk + tag + 计数）、删除会话（session + message + feedback + 日志）、问答落库（消息 + 活跃时间 + 日志 + 热度）均为事务包裹，EXIT HANDLER + ROLLBACK + RESIGNAL。
- 隔离级别选 **READ COMMITTED**（高并发问答写入、减少间隙锁死锁），强一致用原子 UPDATE / 行锁。
- 并发复现：丢失更新（期望 2 实测 1）、幻读、死锁（实测捕获 ERROR 1213），证据见 `docs/evidence/事务与并发_实测记录.md`。

## 7. 状态 CHECK 与补丁

`01_schema.sql` 初始 `document.status CHECK (0,1,2,3)`；后端状态机用 6 状态（0草稿/1已发布/2处理中/3失败/4待审核/5已归档），由 `06_backend_workflow_patch.sql` 扩为 (0,1,2,3,4,5) 并建 idx_doc_workflow。容器初始化脚本 `docker/mysql/init/00-init.sh` 按顺序执行：建表 → 索引 → 状态补丁 → 种子数据，保证开箱即用。
