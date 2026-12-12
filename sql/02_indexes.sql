/* ============================================================================
 * AI 智能知识库问答平台 —— 索引设计脚本 (indexes.sql)
 * 对应评分：索引设计与 SQL 优化 5 分（MySQL 核心技术 15 分中最重的一块）
 *
 * 【使用顺序】
 *   1) 先执行 01_schema.sql 建表（此时大表上【没有任何】业务索引）
 *   2) 执行 03_explain_compare.sql 的"优化前"部分 → 记录全表扫描证据
 *   3) 执行本脚本 02_indexes.sql 建索引
 *   4) 再执行 03_explain_compare.sql 的"优化后"部分 → 记录走索引证据
 *
 * 【四类核心查询与索引对应】
 *   Q1 按 session 拉消息      -> idx_msg_session_time (session_id, created_at DESC)
 *   Q2 按用户查会话            -> idx_session_user_time (user_id, status, updated_at DESC)
 *   Q3 按关键词搜文档          -> FULLTEXT ngram 全文索引 + 覆盖索引 idx_doc_kb_title
 *   Q4 按时间统计              -> idx_log_created_at (created_at) 覆盖索引
 * ========================================================================== */

USE ai_kb_qa;

/* ----------------------------------------------------------------------------
 * Q1: 按 session 拉消息（最高频查询：打开一个会话，拉取最近 20 条消息）
 * SQL: SELECT * FROM chat_message WHERE session_id = ?
 *      ORDER BY created_at DESC LIMIT 20;
 *
 * 索引: (session_id, created_at DESC)
 * 理由:
 *   - 等值列 session_id 放最左（最左前缀原则），快速定位到单个会话的消息；
 *   - 第二列 created_at DESC 直接满足 ORDER BY ... DESC，避免 filesort；
 *   - 复合索引一次性覆盖"过滤 + 排序"，EXPLAIN 里 type=ref、Extra 无 Using filesort。
 * 反例（索引失效）: 若把 created_at 放第一列，WHERE 里没有它 → 最左前缀不满足 → 全表扫描。
 * -------------------------------------------------------------------------- */
CREATE INDEX idx_msg_session_time ON chat_message (session_id, created_at DESC);

/* ----------------------------------------------------------------------------
 * Q1-补充: 覆盖索引演示（只查固定列，避免回表）
 * 若前端只要 message_id/role/content 三列做消息列表，可建覆盖索引，Extra 出现 Using index。
 * 注意：content 是 TEXT，整列放进索引代价大，这里用前缀索引演示"部分覆盖"思路；
 * 实际项目若需完全覆盖，建议把 content 拆到附属表或改用 ES。
 * -------------------------------------------------------------------------- */
CREATE INDEX idx_msg_session_cover ON chat_message (session_id, created_at DESC, role, message_id);

/* ----------------------------------------------------------------------------
 * Q2: 按用户查会话（"我的会话列表"）
 * SQL: SELECT session_id, title, updated_at FROM chat_session
 *      WHERE user_id = ? AND status = 1 ORDER BY updated_at DESC LIMIT 20;
 *
 * 索引: (user_id, status, updated_at DESC)
 * 理由:
 *   - user_id 等值最左定位；status 等值进一步收窄；
 *   - updated_at DESC 满足排序，避免 filesort；
 *   - 三列联合让查询变为 ref + Using index condition，几万行数据毫秒级返回。
 * -------------------------------------------------------------------------- */
CREATE INDEX idx_session_user_time ON chat_session (user_id, status, updated_at DESC);

/* ----------------------------------------------------------------------------
 * Q3: 按关键词搜文档
 *
 * 【失效场景】SELECT doc_id,title FROM document WHERE title LIKE '%知识%';
 *   前置通配符 % 让 B+Tree 有序性失效 → 全表扫描（优化前的证据）。
 *
 * 【方案A：全文索引（中文必须配 ngram 分词器）】—— 主推
 *   ALTER TABLE document ADD FULLTEXT INDEX ft_doc_title_content (title, content) WITH PARSER ngram;
 *   查询: SELECT doc_id, title FROM document
 *         WHERE MATCH(title, content) AGAINST('知识库' IN BOOLEAN MODE);
 *   说明: MySQL 8.0 内置 ngram parser，支持中文按字分词(默认 ngram_token_size=2)。
 *         全文索引是倒排索引，天然适合"包含关键词"搜索。
 *   注意: 需在 my.ini 设置 [mysqld] ngram_token_size=2 后重启才生效。
 *
 * 【方案B：覆盖索引减少回表】—— 辅助
 *   若业务退化为前缀匹配 LIKE '知识%'（不带前置 %），B+Tree 索引可用：
 *   索引 (kb_id, title) 既能按库过滤，又能让 SELECT title 走覆盖索引 Using index。
 * -------------------------------------------------------------------------- */
CREATE FULLTEXT INDEX ft_doc_title_content ON document (title, content) WITH PARSER ngram;
CREATE INDEX idx_doc_kb_title ON document (kb_id, title);

/* ----------------------------------------------------------------------------
 * Q4: 按时间统计（运营看板：统计每日消息/操作量）
 * SQL: SELECT DATE(created_at) d, COUNT(*) FROM operation_log
 *      WHERE created_at >= '2026-12-01' AND created_at < '2026-12-08'
 *      GROUP BY DATE(created_at);
 *
 * 索引: (created_at)
 * 理由:
 *   - 范围查询走 B+Tree 区间扫描，type=range；
 *   - 【关键坑】WHERE 里对列用函数（如 DATE(created_at)='2026-12-01'）会让索引失效！
 *     正确写法是"列裸写 + 范围"，函数只放在 SELECT/GROUP BY 的输出列上。
 *   - 若只统计条数，索引 (created_at) 即为覆盖索引（Extra: Using index），无需回表。
 * -------------------------------------------------------------------------- */
CREATE INDEX idx_log_created_at ON operation_log (created_at);

/* ----------------------------------------------------------------------------
 * 补充索引：外键逻辑关联字段（大表虽然不建物理外键，但必须建索引支撑 JOIN）
 * -------------------------------------------------------------------------- */
CREATE INDEX idx_chunk_doc   ON document_chunk (doc_id);
CREATE INDEX idx_chunk_kb    ON document_chunk (kb_id);
CREATE INDEX idx_qa_kb       ON qa_pair (kb_id);
CREATE INDEX idx_msg_role    ON chat_message (role);
CREATE INDEX idx_log_user    ON operation_log (user_id);
CREATE INDEX idx_log_op      ON operation_log (operation);
CREATE INDEX idx_session_kb  ON chat_session (kb_id);

/* ----------------------------------------------------------------------------
 * 索引使用情况自检（建完索引后跑，确认索引被创建）
 * SHOW INDEX FROM chat_message;
 * SHOW INDEX FROM chat_session;
 * SHOW INDEX FROM document;
 * SHOW INDEX FROM operation_log;
 * -------------------------------------------------------------------------- */

/* ============================================================================
 * 【索引设计原则小结 —— 答辩可讲】
 * 1. 最左前缀：复合索引 (a,b,c) 只有从 a 开始连续使用才生效。
 * 2. 等值在前，范围在后：等值列放左边，范围/排序列放右边。
 * 3. 覆盖索引：查询列都在索引里 → Using index，免回表（聚簇索引只扫一遍）。
 * 4. 避免索引失效：
 *    - 列上用函数/隐式类型转换（ DATE(col)、字符串列传数字 ）
 *    - LIKE 前置 %（'%xx'）
 *    - OR 连接非索引列
 *    - 复合索引不满足最左前缀
 *    - 对列做运算（ col + 1 = 5 ）
 * 5. 索引不是越多越好：每个二级索引都携带主键、占空间、拖慢写（INSERT/UPDATE
 *    要维护所有索引）。本平台读多写少，故对查询热点建索引，写多列克制。
 * ========================================================================== */
