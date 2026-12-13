/* ============================================================================
 * AI 智能知识库问答平台 —— EXPLAIN 优化前后对比脚本
 * 对应评分：索引设计与 SQL 优化 5 分（需留下"优化前全表扫描 → 优化后走索引"证据）
 *
 * 【怎么留下证据（截图要点）】
 *   1. 建表后、建索引前，执行本文件"第一部分"，把 4 条 EXPLAIN 结果截图
 *      → 关键看 type=ALL、key=NULL、rows≈全表行数、Extra=Using where/filesort
 *   2. 执行 02_indexes.sql 建索引
 *   3. 执行本文件"第二部分"，同样 4 条 EXPLAIN 截图
 *      → 关键看 type=ref/range、key=具体索引名、rows 骤降、Extra=Using index
 *   4. 两张图并排放进报告/答辩 PPT，配文字说明
 *
 * 【EXPLAIN 字段速记（答辩常考）】
 *   type: system>const>eq_ref>ref>range>index>ALL（ALL=全表扫描最差）
 *   key : 实际用到的索引；NULL 表示没用索引
 *   rows: 预计扫描行数（越小越好）
 *   Extra: Using filesort(额外排序,差) / Using temporary(临时表,差)
 *          Using index(覆盖索引,好) / Using index condition(索引下推,好)
 * ========================================================================== */

USE ai_kb_qa;

/* ============================================================================
 * 第一部分：优化前（此时大表上无业务索引）
 * 前提：只执行了 01_schema.sql，【未】执行 02_indexes.sql
 * ========================================================================== */

-- 【Q1 优化前】按 session 拉消息
-- 预期: type=ALL, key=NULL, rows=全表, Extra=Using where; Using filesort
EXPLAIN SELECT message_id, session_id, role, content, created_at
FROM chat_message
WHERE session_id = 7000000000000000001
ORDER BY created_at DESC
LIMIT 20;

-- 【Q2 优化前】按用户查会话
-- 预期: type=ALL, key=NULL, rows=全表, Extra=Using where; Using filesort
EXPLAIN SELECT session_id, title, updated_at
FROM chat_session
WHERE user_id = 1 AND status = 1
ORDER BY updated_at DESC
LIMIT 20;

-- 【Q3 优化前】按关键词搜文档（前置 % 导致索引失效，且此时也没有全文索引）
-- 预期: type=ALL, key=NULL, rows=全表, Extra=Using where
EXPLAIN SELECT doc_id, title
FROM document
WHERE title LIKE '%知识库%';

-- 【Q4 优化前】按时间统计（列上用了函数 DATE()，即使有索引也会失效）
-- 预期: type=ALL, key=NULL, rows=全表, Extra=Using where; Using temporary; Using filesort
EXPLAIN SELECT DATE(created_at) AS d, COUNT(*)
FROM operation_log
WHERE created_at >= '2026-12-01' AND created_at < '2026-12-08'
GROUP BY DATE(created_at);


/* ============================================================================
 * ！！！在此处暂停：执行 02_indexes.sql 建索引，再继续第二部分 ！！！
 * ========================================================================== */


/* ============================================================================
 * 第二部分：优化后（已执行 02_indexes.sql）
 * ========================================================================== */

-- 【Q1 优化后】按 session 拉消息
-- 预期: type=ref, key=idx_msg_session_time, rows≈单会话消息数(几十), Extra 无 filesort
-- 讲解: 复合索引 (session_id, created_at DESC) 同时完成过滤和排序。
EXPLAIN SELECT message_id, session_id, role, content, created_at
FROM chat_message
WHERE session_id = 7000000000000000001
ORDER BY created_at DESC
LIMIT 20;

-- 【Q1' 覆盖索引版】只取索引内列 -> Extra=Using index（免回表）
EXPLAIN SELECT message_id, role, created_at
FROM chat_message
WHERE session_id = 7000000000000000001
ORDER BY created_at DESC
LIMIT 20;

-- 【Q2 优化后】按用户查会话
-- 预期: type=ref, key=idx_session_user_time, rows 骤降, Extra=Using index condition
EXPLAIN SELECT session_id, title, updated_at
FROM chat_session
WHERE user_id = 1 AND status = 1
ORDER BY updated_at DESC
LIMIT 20;

-- 【Q3 优化后-A】全文索引（中文 ngram）
-- 预期: type=fulltext, key=ft_doc_title_content, rows=1, Extra=Using where
-- 前提: my.ini 配了 ngram_token_size=2 且已重启 MySQL
EXPLAIN SELECT doc_id, title
FROM document
WHERE MATCH(title, content) AGAINST('知识库' IN BOOLEAN MODE);

-- 【Q3 优化后-B】前缀匹配 + 覆盖索引
-- 预期: type=ref/range, key=idx_doc_kb_title, Extra=Using index
EXPLAIN SELECT title
FROM document
WHERE kb_id = 1 AND title LIKE '知识%';

-- 【Q4 优化后】按时间统计（列裸写 + 范围，索引生效）
-- 预期: type=range, key=idx_log_created_at, rows=区间行数, Extra=Using index condition; Using temporary
-- 讲解: 索引用于 WHERE 范围扫描；GROUP BY 的阶段仍需临时表做聚合，但已从"全表+临时表"
--       降为"索引区间+临时表"，rows 大幅下降。
EXPLAIN SELECT DATE(created_at) AS d, COUNT(*)
FROM operation_log
WHERE created_at >= '2026-12-01' AND created_at < '2026-12-08'
GROUP BY DATE(created_at);

-- 【Q4 反例验证】把函数放回 WHERE（复现索引失效）—— 故意贴这个截图说明"为什么列不能包函数"
EXPLAIN SELECT DATE(created_at) AS d, COUNT(*)
FROM operation_log
WHERE DATE(created_at) = '2026-12-01'
GROUP BY DATE(created_at);
-- 预期: type=ALL（即使建了 created_at 索引也失效！），印证"列上用函数 → 索引失效"


/* ============================================================================
 * 【加分题】深分页优化（评分标准答辩题库：LIMIT 1000000, 10 如何优化）
 * ----------------------------------------------------------------------------
 * 问题: LIMIT 1000000,10 需要先扫描并丢弃前 100 万行，再取 10 行 -> 极慢。
 * 优化: 用"延迟关联 / 游标(书签)分页" —— 先在索引上定位主键，再回表取数据。
 *
 * 反例(慢):
 *   SELECT * FROM chat_message ORDER BY created_at DESC LIMIT 1000000, 10;
 * 优化(快): 借助"自增/雪花 ID 有序"特性，用上一页最后一条的 ID 做游标：
 *   SELECT * FROM chat_message
 *   WHERE message_id < :last_seen_id
 *   ORDER BY message_id DESC LIMIT 10;
 *   -> type=range, key=PRIMARY, rows=10，不再扫描前 100 万行。
 * ========================================================================== */
EXPLAIN SELECT message_id, session_id, role, created_at
FROM chat_message
WHERE message_id < 6000000000000000001
ORDER BY message_id DESC
LIMIT 10;
