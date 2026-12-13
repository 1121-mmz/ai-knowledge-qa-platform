/* ============================================================================
 * 演示数据生成（仅用于 EXPLAIN 前后对比演示，非丙的 100 万正式数据）
 * 造约 2 万条 chat_message + 2 万条 operation_log，足以让优化前后差异明显。
 * 真正 100 万数据由队友丙的脚本负责，本脚本不与之冲突。
 * 执行：mysql -uroot -p < sql/00_seed_for_explain.sql
 * ========================================================================== */
USE ai_kb_qa;

-- 关掉外键校验加速（本脚本只加数据不破坏引用）
SET FOREIGN_KEY_CHECKS = 0;
SET SESSION cte_max_recursion_depth = 30000;

-- === 基础数据 ===
INSERT INTO sys_user (user_id, username, password_hash, real_name) VALUES
  (1,'admin','$2a$10$xxx','管理员'),
  (2,'kbadmin','$2a$10$xxx','知识库管理员'),
  (3,'user1','$2a$10$xxx','普通用户1'),
  (4,'user2','$2a$10$xxx','普通用户2');
INSERT INTO sys_user_role (user_id, role_id) VALUES (1,1),(2,2),(3,3),(4,3);
INSERT INTO knowledge_base (kb_id, kb_name, owner_id) VALUES
  (1,'产品知识库',2),(2,'技术文档库',2);
INSERT INTO category (category_id, kb_id, category_name) VALUES
  (1,1,'常见问题'),(2,1,'操作指南');
INSERT INTO tag (tag_id, tag_name) VALUES (1,'RAG'),(2,'教程'),(3,'FAQ');

-- === 文档（10 篇，含中文关键词供全文检索）===
INSERT INTO document (doc_id, kb_id, uploader_id, title, content, status)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<10)
SELECT 8000000000000000000 + n,
       1, 2,
       CONCAT('知识库使用教程 第', n, '篇'),
       CONCAT('本篇介绍AI智能知识库问答平台的使用方法，包括文档上传、分块检索与RAG问答。第', n, '篇内容。'),
       1
FROM seq;

-- === 文档分块（每篇 3 块）===
INSERT INTO document_chunk (chunk_id, doc_id, kb_id, chunk_index, content, token_count)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<30)
SELECT 8100000000000000000 + n,
       8000000000000000000 + ((n-1) DIV 3 + 1),
       1, (n-1) MOD 3,
       CONCAT('这是第', n, '个分块，内容关于知识库问答与向量检索。'),
       128
FROM seq;

INSERT INTO document_tag (doc_id, tag_id)
SELECT 8000000000000000000 + n, ((n-1) MOD 3) + 1
FROM (WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<10) SELECT n FROM seq) t;

-- === 会话（100 个）===
INSERT INTO chat_session (session_id, user_id, kb_id, title, last_active)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<100)
SELECT 7000000000000000000 + n,
       ((n-1) MOD 4) + 1, 1,
       CONCAT('会话', n),
       DATE_ADD('2026-12-01 00:00:00', INTERVAL n MINUTE)
FROM seq;

-- === 消息（20000 条，模拟 100 个会话各 200 条）===
INSERT INTO chat_message (message_id, session_id, role, content, token_count, created_at)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<20000)
SELECT 6000000000000000000 + n,
       7000000000000000000 + (((n-1) DIV 200) + 1),
       IF(n MOD 2 = 0, 'assistant', 'user'),
       CONCAT('消息内容 ', n, '：请介绍知识库的检索原理与索引优化方法。'),
       256,
       DATE_ADD('2026-12-01 00:00:00', INTERVAL n SECOND)
FROM seq;

-- === 问答对（1000 条）===
INSERT INTO qa_pair (qa_id, kb_id, question, answer, hit_count)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<1000)
SELECT 5000000000000000000 + n, 1,
       CONCAT('问题', n, '：如何使用知识库？'),
       CONCAT('答案', n, '：上传文档后系统自动分块并建立向量索引，即可问答。'),
       n
FROM seq;

-- === 操作日志（20000 条，覆盖 12/01~12/08 供时间统计）===
INSERT INTO operation_log (log_id, user_id, operation, target_type, created_at)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<20000)
SELECT 4000000000000000000 + n,
       ((n-1) MOD 4) + 1,
       'ASK', 'session',
       DATE_ADD('2026-12-01 00:00:00', INTERVAL n MINUTE)
FROM seq;

SET FOREIGN_KEY_CHECKS = 1;

-- === 核对数据量 ===
SELECT 'sys_user' t, COUNT(*) n FROM sys_user
UNION ALL SELECT 'document', COUNT(*) FROM document
UNION ALL SELECT 'document_chunk', COUNT(*) FROM document_chunk
UNION ALL SELECT 'chat_session', COUNT(*) FROM chat_session
UNION ALL SELECT 'chat_message', COUNT(*) FROM chat_message
UNION ALL SELECT 'qa_pair', COUNT(*) FROM qa_pair
UNION ALL SELECT 'operation_log', COUNT(*) FROM operation_log;
