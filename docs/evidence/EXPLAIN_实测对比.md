# EXPLAIN 优化前后实测对比（真机 MySQL 8.0.27）

> 数据来源：本机 MySQL 8.0.27 真实执行，`ngram_token_size=2`。
> 演示数据量：chat_message 20,000 行 / operation_log 20,000 行 / chat_session 100 行 / document 10 行。
> 命令：先在无业务索引状态跑"优化前"，建 `02_indexes.sql` 后跑"优化后"。
> 说明：截图时把下面 EXPLAIN 结果贴进命令行即可还原；本文件是文本版证据。

---

## Q1 按 session 拉消息

```sql
SELECT message_id, session_id, role, content, created_at
FROM chat_message WHERE session_id = 7000000000000000001
ORDER BY created_at DESC LIMIT 20;
```

| 阶段 | type | key | rows | Extra |
|------|------|-----|------|-------|
| 优化前 | **ALL** | NULL | 20000 | Using where; **Using filesort** |
| 优化后 | **ref** | idx_msg_session_time | **200** | NULL |

要点：`type` 从 ALL→ref，`rows` 从 20000→200（每会话 200 条），filesort 消失（`(session_id, created_at DESC)` 同时满足过滤与排序）。

**覆盖索引版**（只取索引内列，强制走 cover 索引）：
```
type=ref  key=idx_msg_session_cover  rows=200  Extra=Using index   ← 免回表
```

---

## Q2 按用户查会话

```sql
SELECT session_id, title, updated_at FROM chat_session
WHERE user_id = 1 AND status = 1 ORDER BY updated_at DESC LIMIT 20;
```

| 阶段 | type | key | rows | Extra |
|------|------|-----|------|-------|
| 优化前 | **ALL** | NULL | 100 | Using where; Using filesort |
| 优化后 | **ref** | idx_session_user_time | **25** | NULL |

要点：`(user_id, status, updated_at DESC)` 三列联合，过滤+排序一步到位。

---

## Q3 按关键词搜文档

```sql
-- 优化前（前置 %，索引失效）
SELECT doc_id, title FROM document WHERE title LIKE '%知识库%';

-- 优化后（全文索引 ngram）
SELECT doc_id, title FROM document
WHERE MATCH(title, content) AGAINST('知识库' IN BOOLEAN MODE);
```

| 阶段 | type | key | rows | Extra |
|------|------|-----|------|-------|
| 优化前 LIKE '%x%' | **ALL** | NULL | 10 | Using where |
| 优化后 MATCH AGAINST | **fulltext** | ft_doc_title_content | **1** | Using where |
| 优化后 前缀'知识%'+覆盖 | index | idx_doc_kb_title | 10 | **Using index** |

要点：中文搜索必须用 `WITH PARSER ngram` 的全文索引；`LIKE '%x%'` 前置通配符必然全表扫描。

---

## Q4 按时间统计

```sql
SELECT DATE(created_at) d, COUNT(*) FROM operation_log
WHERE created_at >= '2026-12-01' AND created_at < '2026-12-08'
GROUP BY DATE(created_at);
```

| 阶段 | type | key | rows | Extra |
|------|------|-----|------|-------|
| 优化前 | **ALL** | NULL | 20000 | Using where; Using temporary |
| 优化后 | **range** | idx_log_created_at | **10000** | Using where; **Using index**; Using temporary |

要点：把 `DATE(created_at)='...'` 改写成"列裸写 + 范围查询"，索引才生效。

**反例实测**（WHERE 里保留函数，即使有索引也退化为全索引扫描）：
```
WHERE DATE(created_at) = '2026-12-01'
type=index  key=idx_log_created_at  rows=20000  Extra=Using where; Using index
→ 扫描全部 20000 行索引，印证"列上用函数 → 索引失效（退化为全索引扫描）"
```

---

## 加分：深分页优化（LIMIT 10000,10）

用的是 `EXPLAIN ANALYZE`，看真实耗时（actual time）：

| 版本 | 实际扫描行 | 实际耗时 | 说明 |
|------|-----------|---------|------|
| 原版 `ORDER BY created_at DESC LIMIT 10000,10` | 索引扫 20000 行 + 排序 10010 行 | **8.05 ms** | `Using filesort` |
| 游标版 `WHERE message_id < :lastId ORDER BY message_id DESC LIMIT 10` | 主键范围扫 **10 行** | **0.028 ms** | `Backward index scan` |

**快约 287 倍**。原版需要跳过前 10000 行、MySQL 实际扫描了 20000 行再排序；游标版借雪花 ID 趋势递增特性，用主键范围直接定位，只取 10 行。

---

## 证据留存说明

- 上述表格是文本版证据，答辩时可现场执行 `sql/03_explain_compare.sql` 复现。
- 若需图片证据：把每个 EXPLAIN 的命令行输出截图，按"优化前 / 优化后"并排放入报告。
- `EXPLAIN ANALYZE` 是 MySQL 8.0.18+ 特性，会真正执行 SQL 并给出 actual time，比普通 EXPLAIN 的估算 rows 更有说服力。
