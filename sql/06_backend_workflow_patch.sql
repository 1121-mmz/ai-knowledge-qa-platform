-- Java 后端文档审核状态补丁
-- 前置：已经执行乙的 sql/01_schema.sql
-- 作用：在原有 0/1/2/3 四种状态上增加 4=待审核、5=已归档，
--       不新增业务表，继续使用 operation_log 记录状态变更人、时间和备注。

USE ai_kb_qa;

SET @drop_check_sql = (
    SELECT IF(
        COUNT(*) > 0,
        'ALTER TABLE document DROP CHECK chk_doc_status',
        'SELECT 1'
    )
    FROM information_schema.table_constraints
    WHERE constraint_schema = DATABASE()
      AND table_name = 'document'
      AND constraint_type = 'CHECK'
      AND constraint_name = 'chk_doc_status'
);
PREPARE drop_check_stmt FROM @drop_check_sql;
EXECUTE drop_check_stmt;
DEALLOCATE PREPARE drop_check_stmt;

ALTER TABLE document
    MODIFY COLUMN status TINYINT NOT NULL DEFAULT 1
    COMMENT '状态:0草稿 1已发布 2处理中 3失败 4待审核 5已归档';

ALTER TABLE document
    ADD CONSTRAINT chk_doc_status CHECK (status IN (0,1,2,3,4,5));

SET @has_workflow_index = (
    SELECT COUNT(*)
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'document'
      AND index_name = 'idx_doc_workflow'
);
SET @create_index_sql = IF(
    @has_workflow_index = 0,
    'CREATE INDEX idx_doc_workflow ON document (kb_id, status, deleted, created_at)',
    'SELECT 1'
);
PREPARE create_index_stmt FROM @create_index_sql;
EXECUTE create_index_stmt;
DEALLOCATE PREPARE create_index_stmt;
