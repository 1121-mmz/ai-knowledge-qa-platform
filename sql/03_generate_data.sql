-- =====================================================================
-- 100 万级数据生成（对齐tcy的 15 表 schema：数据库 ai_kb_qa，雪花 ID）
-- 前置：先执行tcy的 sql/01_schema.sql 建库建表（含 3 类角色）
-- 运行：mysql -uroot -p --default-character-set=utf8mb4 < 03_generate_data.sql
--
-- 主键方案（对齐tcy的"雪花 ID"约定）：
--   小表(用户/知识库) 自增；大表用趋势递增的大整数 ID，前缀与tcy的 seed 一致：
--   会话 7000... / 消息 6000... / 日志 4000... / 文档 8000... / 分块 8100... / 问答对 5000...
-- 说明：本脚本幂等，可反复执行（先清空再重灌）。
-- =====================================================================
SET NAMES utf8mb4;
USE ai_kb_qa;

-- 递归 CTE 深度上限（100 万行必须调大）+ 关外键/唯一键校验加速
SET SESSION cte_max_recursion_depth = 2000000;
SET FOREIGN_KEY_CHECKS = 0;
SET UNIQUE_CHECKS = 0;

-- 清空旧数据（可重复执行）
DELETE FROM feedback;
DELETE FROM favorite;
DELETE FROM document_tag;
DELETE FROM document_chunk;
DELETE FROM chat_message;
DELETE FROM operation_log;
DELETE FROM qa_pair;
DELETE FROM chat_session;
DELETE FROM document;
DELETE FROM category;
DELETE FROM knowledge_base;
DELETE FROM sys_user_role;
DELETE FROM sys_user;
DELETE FROM tag;

-- ---------------------------------------------------------------------
-- 1) 用户 1000（自增小表，user1 后续演示主从/事务用）
-- ---------------------------------------------------------------------
INSERT INTO sys_user (user_id, username, password_hash, real_name)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 1000)
SELECT n, CONCAT('user', n), '$2a$10$xxx', CONCAT('用户', n)
FROM seq;

-- ---------------------------------------------------------------------
-- 2) 知识库 10（自增小表）
-- ---------------------------------------------------------------------
INSERT INTO knowledge_base (kb_id, kb_name, owner_id)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 10)
SELECT n, CONCAT('知识库', n), (n - 1) % 1000 + 1
FROM seq;

-- ---------------------------------------------------------------------
-- 3) 文档 1000 + 分块 3000（供触发器"删文档级联清分块"演示）
-- ---------------------------------------------------------------------
INSERT INTO document (doc_id, kb_id, uploader_id, title, content, chunk_count)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 1000)
SELECT 8000000000000000000 + n,
       (n - 1) % 10 + 1,
       (n - 1) % 1000 + 1,
       CONCAT('文档', n),
       CONCAT('这是第', n, '篇文档的正文内容，用于知识库问答检索。'),
       3
FROM seq;

INSERT INTO document_chunk (chunk_id, doc_id, kb_id, chunk_index, content, token_count)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 3000)
SELECT 8100000000000000000 + n,
       8000000000000000000 + ((n - 1) DIV 3 + 1),
       ((n - 1) DIV 3) % 10 + 1,
       (n - 1) MOD 3,
       CONCAT('分块内容-', n),
       128
FROM seq;

-- ---------------------------------------------------------------------
-- 4) 会话 20000（雪花 ID；user_id 逻辑外键指向 sys_user）
-- ---------------------------------------------------------------------
INSERT INTO chat_session (session_id, user_id, kb_id, title, status, last_active)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 20000)
SELECT 7000000000000000000 + n,
       (n - 1) % 1000 + 1,
       (n - 1) % 10 + 1,
       CONCAT('会话', n),
       1,
       NOW() - INTERVAL MOD(n, 30) DAY
FROM seq;

-- ---------------------------------------------------------------------
-- 5) 消息 1000000（主战场，雪花 ID；user/assistant 交替，约 1/7 关联文档）
--    2 万会话 × 50 消息 = 100 万
-- ---------------------------------------------------------------------
INSERT INTO chat_message (message_id, session_id, role, content, token_count, ref_doc_ids, created_at)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 1000000)
SELECT 6000000000000000000 + n,
       7000000000000000000 + ((n - 1) DIV 50 + 1),
       IF(MOD(n, 2) = 1, 'user', 'assistant'),
       CONCAT('消息内容-', n),
       MOD(n, 512) + 1,
       IF(MOD(n, 7) = 0, CAST(8000000000000000000 + MOD(n, 1000) + 1 AS CHAR), NULL),
       NOW() - INTERVAL MOD(n, 30) DAY
FROM seq;

-- ---------------------------------------------------------------------
-- 6) 操作日志 200000（第二主战场；operation 用tcy的枚举，target_id 指向真实对象）
-- ---------------------------------------------------------------------
INSERT INTO operation_log (log_id, user_id, operation, target_type, target_id, detail, ip, created_at)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 200000)
SELECT 4000000000000000000 + n,
       (n - 1) % 1000 + 1,
       ELT(1 + MOD(n, 5), 'LOGIN', 'UPLOAD_DOC', 'ASK', 'DELETE_SESSION', 'DOWNLOAD'),
       ELT(1 + MOD(n, 5), 'system', 'document', 'qa', 'session', 'document'),
       CASE MOD(n, 5)
         WHEN 0 THEN NULL
         WHEN 1 THEN CAST(8000000000000000000 + MOD(n, 1000) + 1 AS CHAR)  -- UPLOAD_DOC -> 文档
         WHEN 2 THEN CAST(5000000000000000000 + MOD(n, 1000) + 1 AS CHAR)  -- ASK -> 问答对
         WHEN 3 THEN CAST(7000000000000000000 + MOD(n, 1000) + 1 AS CHAR)  -- DELETE_SESSION -> 会话
         WHEN 4 THEN CAST(8000000000000000000 + MOD(n, 1000) + 1 AS CHAR)  -- DOWNLOAD -> 文档
       END,
       CONCAT('操作详情-', n),
       CONCAT('192.168.1.', MOD(n, 255)),
       NOW() - INTERVAL MOD(n, 30) DAY
FROM seq;

-- ---------------------------------------------------------------------
-- 7) 问答对 1000（热度统计演示用；hit_count 先给随机值，之后由存储过程重算）
-- ---------------------------------------------------------------------
INSERT INTO qa_pair (qa_id, kb_id, question, answer, hit_count)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 1000)
SELECT 5000000000000000000 + n,
       (n - 1) % 10 + 1,
       CONCAT('问题', n, '：如何使用知识库？'),
       CONCAT('答案', n, '：上传文档后系统自动分块并建立向量索引，即可问答。'),
       MOD(n, 100)
FROM seq;

SET FOREIGN_KEY_CHECKS = 1;
SET UNIQUE_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 现场 COUNT(*) 验证（硬门槛：chat_message 必须 >= 100 万）
-- ---------------------------------------------------------------------
SELECT 'sys_user'       AS tbl, COUNT(*) AS rows_cnt FROM sys_user       UNION ALL
SELECT 'knowledge_base' AS tbl, COUNT(*) AS rows_cnt FROM knowledge_base UNION ALL
SELECT 'document'       AS tbl, COUNT(*) AS rows_cnt FROM document       UNION ALL
SELECT 'document_chunk' AS tbl, COUNT(*) AS rows_cnt FROM document_chunk UNION ALL
SELECT 'chat_session'   AS tbl, COUNT(*) AS rows_cnt FROM chat_session   UNION ALL
SELECT 'chat_message'   AS tbl, COUNT(*) AS rows_cnt FROM chat_message   UNION ALL
SELECT 'operation_log'  AS tbl, COUNT(*) AS rows_cnt FROM operation_log  UNION ALL
SELECT 'qa_pair'        AS tbl, COUNT(*) AS rows_cnt FROM qa_pair;
