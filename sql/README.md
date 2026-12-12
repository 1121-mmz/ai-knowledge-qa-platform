# zmm（数据库数据 / 运维）—— 交付物总览（已对齐tcy的 ai_kb_qa schema）

本目录是你这个角色的交付物。**建库建表已统一到tcy的 `sql/01_schema.sql`（15 张表，数据库 `ai_kb_qa`）**，你负责的数据 / 触发器 / binlog / 主从全部基于这套表结构。

## 交付物 → 文件映射

| # | 任务 | 文件 | 分值/门槛 |
|---|------|------|-----------|
| — | 建库建表 | `sql/01_schema.sql`（tcy） | 团队共用 |
| 1 | 100 万数据生成 | `03_generate_data.sql`（SQL 版）/ `DataGenerator.java`（Java 版） | ⚠️ 硬门槛 |
| 2 | 存储过程 / 触发器 | `02_stored_procedures_triggers.sql` | 实验三 |
| 3 | binlog 恢复演练 | `04_binlog_recovery.md` | 3 分 |
| 4 | 主从复制 / 读写分离 | `05_master_slave.md` | 2 分 |

> 旧的 `schema.sql`（zmm早期 6 表库 knowledge_qa）已废弃，见该文件顶部说明。

## 执行顺序（现场演示）

```bash
# 1. 建库建表（tcy的 15 表，含 3 类角色）
mysql -uroot -p --default-character-set=utf8mb4 < sql/01_schema.sql

# 2. 灌 123 万数据（二选一）
mysql -uroot -p --default-character-set=utf8mb4 < sql/03_generate_data.sql
#   （Java 版：javac -encoding UTF-8 -cp mysql-connector-j-8.0.33.jar DataGenerator.java
#              java -cp ".;mysql-connector-j-8.0.33.jar" DataGenerator）

# 3. 建触发器 / 存储过程
mysql -uroot -p --default-character-set=utf8mb4 < sql/02_stored_procedures_triggers.sql

# 4. binlog 演练 / 主从复制：照 04、05 两份 md 操作
```

## 数据规模（默认参数，对齐tcy的雪花 ID 前缀）

| 表 | 行数 | 主键 |
|---|---|---|
| sys_user | 1,000 | 自增 |
| knowledge_base | 10 | 自增 |
| document | 1,000 | 8000… |
| document_chunk | 3,000 | 8100… |
| chat_session | 20,000 | 7000… |
| **chat_message** | **1,000,000** ← 主战场 | 6000… |
| operation_log | 200,000 | 4000… |
| qa_pair | 1,000 | 5000… |
| **合计** | **≈ 1,225,000** | |

`chat_message` 单表就 100 万，`COUNT(*)` 直接过线。

## 现场演示 checklist（照着打分点过）

1. **数据**：`SELECT COUNT(*) FROM ai_kb_qa.chat_message;` → 1000000，截图。
2. **触发器**：造 1 文档 + 3 分块 → `DELETE` 文档 → 分块自动清空（见 02 文件自测注释），截图。
3. **存储过程**：`CALL sp_stat_qa_hot();` → `SELECT * FROM qa_pair ORDER BY hit_count DESC LIMIT 10;`，截图。
4. **binlog**：删 1 万消息 → `mysqlbinlog --stop-datetime` 恢复 → COUNT 回 100 万，三张截图（见 04）。
5. **主从**：`SHOW REPLICA STATUS` IO/SQL 双 Yes + 主写从读，截图；背"三线程 + 延迟处理"（见 05）。

## 常见坑

- **递归 CTE 深度**：100 万必须 `SET SESSION cte_max_recursion_depth = 2000000;`（脚本已带）。
- **加速**：Java 版靠 `rewriteBatchedStatements=true` + 批量 + 多线程；SQL 版靠 `FOREIGN_KEY_CHECKS=0` + 单条 CTE。
- **删文档不报外键错**：`document_tag`/`favorite` 走 FK 级联，`document_chunk` 由触发器清理。
- **脚本幂等**：03/Java 都会先 `DELETE` 旧数据再灌，可反复跑。
