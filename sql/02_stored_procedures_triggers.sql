-- =====================================================================
-- 存储过程 / 触发器（对应实验三）—— 对齐tcy的 ai_kb_qa schema
-- 前置：已执行tcy的 01_schema.sql；建议先灌数据（03_generate_data.sql）
-- 运行：mysql -uroot -p --default-character-set=utf8mb4 < 02_stored_procedures_triggers.sql
-- =====================================================================
SET NAMES utf8mb4;
USE ai_kb_qa;

-- =====================================================================
-- 触发器：删除文档时级联清理该文档的所有分块
--   说明：tcy的 schema 里 document_chunk.doc_id 是"逻辑外键"（故意不建 FOREIGN KEY
--   级联，避免大表级联删除的大事务/长锁），因此物理删除文档时，分块的级联清理
--   正好由本触发器兜底 —— 这正是"删除文档时触发器级联清理分块"的考点。
--   （document_tag / favorite 走的是外键 ON DELETE CASCADE，与本触发器形成对照）
-- =====================================================================
DELIMITER $$
DROP TRIGGER IF EXISTS trg_doc_delete_cascade_chunks $$
CREATE TRIGGER trg_doc_delete_cascade_chunks
AFTER DELETE ON document
FOR EACH ROW
BEGIN
    DELETE FROM document_chunk WHERE doc_id = OLD.doc_id;
END $$
DELIMITER ;

-- =====================================================================
-- 存储过程：统计热度 —— 用操作日志重算每个问答对(qa_pair)的命中次数
--   热度 = 该问答对被"提问命中(ASK)"的次数，来自 operation_log 的统计聚合。
--   与tcy的 sp_incr_hot_safe(原子自增) 区分：本过程是"批量重算/统计"，
--   适合运营定期校准 hit_count（把日志里的真实访问量落回热度字段）。
-- =====================================================================
DELIMITER $$
DROP PROCEDURE IF EXISTS sp_stat_qa_hot $$
CREATE PROCEDURE sp_stat_qa_hot()
BEGIN
    UPDATE qa_pair q
    LEFT JOIN (
        SELECT CAST(target_id AS UNSIGNED) AS qa_id, COUNT(*) AS cnt
        FROM operation_log
        WHERE target_type = 'qa' AND operation = 'ASK'
        GROUP BY target_id
    ) o ON o.qa_id = q.qa_id
    SET q.hit_count = COALESCE(o.cnt, 0);
END $$
DELIMITER ;

-- =====================================================================
-- 自测脚本（现场演示用，可单独执行）
-- =====================================================================
-- ① 触发器自测：造一个文档 + 3 个分块，删除文档后分块应一并消失
--    INSERT INTO document (doc_id, kb_id, uploader_id, title, content, chunk_count)
--      VALUES (9000000000000000001, 1, 1, '测试文档', '内容', 3);
--    INSERT INTO document_chunk (chunk_id, doc_id, kb_id, chunk_index, content, token_count) VALUES
--      (9100000000000000001, 9000000000000000001, 1, 0, '分块A', 128),
--      (9100000000000000002, 9000000000000000001, 1, 1, '分块B', 128),
--      (9100000000000000003, 9000000000000000001, 1, 2, '分块C', 128);
--    SELECT COUNT(*) FROM document_chunk WHERE doc_id = 9000000000000000001;   -- 3
--    DELETE FROM document WHERE doc_id = 9000000000000000001;
--    SELECT COUNT(*) FROM document_chunk WHERE doc_id = 9000000000000000001;   -- 0（触发器生效）

-- ② 存储过程自测：重算热度，观察 hit_count 变化
--    SELECT qa_id, hit_count FROM qa_pair ORDER BY qa_id LIMIT 5;   -- 重算前
--    CALL sp_stat_qa_hot();
--    SELECT qa_id, hit_count FROM qa_pair ORDER BY hit_count DESC LIMIT 10;  -- 重算后
