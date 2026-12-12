# binlog 恢复演练（对应 3 分）—— 数据库 ai_kb_qa

目标：开 binlog → 故意删一批 `chat_message` → 用 `mysqlbinlog` 按时间点恢复到删除前 → 截图留证。

你机器上 binlog **已经开启**（`E:\mysql-8.0.39\data\` 下有 `binlog.000026`~`000037`），只需确认即可。

> 下面命令在 Git Bash / cmd 都能跑。若 `mysql`/`mysqldump`/`mysqlbinlog` 不在 PATH，
> 用完整路径 `E:\mysql-8.0.39\bin\xxx.exe`。

---

## 第 0 步：确认 binlog 已开（截图 1）

```sql
SHOW VARIABLES LIKE 'log_bin';        -- 应为 ON
SHOW MASTER STATUS;                   -- 记录当前 binlog 文件 + 位置
```

## 第 1 步：删除前做一次完整备份（关键！恢复的"底料"）

```bash
mysqldump -uroot -p --single-transaction --source-data=2 \
  --databases ai_kb_qa > backup.sql
```

> `--source-data=2`（8.0.26+ 新名字，旧版叫 `--master-data=2`）会把备份时刻的
> binlog 文件名+位置写进备份文件注释里，恢复时用它作为"回放的起点"。

## 第 2 步：记录删除前的准确时间（用于 --stop-datetime）

```sql
SELECT NOW();          -- 记下 T0，例如 2026-12-12 21:35:00
```

## 第 3 步：故意删除一批 chat_message（制造"事故"）

```sql
-- 删掉 session_id 在 [7000000000000000001, 7000000000000000200] 的消息
-- （200 个会话 × 50 条 ≈ 10000 条）
DELETE FROM chat_message
WHERE session_id BETWEEN 7000000000000000001 AND 7000000000000000200;

SELECT COUNT(*) FROM chat_message;   -- 截图 2：从 1000000 变成 990000
SHOW MASTER STATUS;                  -- 记录删除后的位置（备用）
```

## 第 4 步：用 mysqlbinlog 按时间点恢复

思路：**备份回滚到删除前 + 用 binlog 重放到 T0 之前**。

```bash
# 4.1 先看 binlog 里都有哪些文件
ls E:/mysql-8.0.39/data/binlog.*

# 4.2 把「备份时刻 → 删除前(T0)」之间的 binlog 事件导出成 SQL
mysqlbinlog --start-datetime="2026-12-12 21:30:00" \
            --stop-datetime="2026-12-12 21:35:00" \
            E:/mysql-8.0.39/data/binlog.000038 > replay.sql

# 4.3 恢复：先回放完整备份（回到删除前），再回放 binlog（到 T0）
mysql -uroot -p < backup.sql
mysql -uroot -p ai_kb_qa < replay.sql
```

> 若按**位置**恢复（更精确，可讲）：把 4.2 换成
> `mysqlbinlog --start-position=<备份时的Pos> --stop-position=<DELETE语句的begin_pos> binlog.000038 > replay.sql`

## 第 5 步：验证恢复成功（截图 3）

```sql
SELECT COUNT(*) FROM chat_message;   -- 应回到 1000000
SELECT * FROM chat_message WHERE session_id = 7000000000000000001 LIMIT 5;
```

---

## 现场演示的"讲"

1. **为什么删了还能回来？** DELETE 之前的所有 INSERT 都记录在 binlog；先用完整备份把表回到删除前，再用 binlog 按时间点把删除前一刻的增量补回来，等价于"跳过"那条 DELETE。
2. **--stop-datetime 怎么定？** 就是删之前 `SELECT NOW()` 记下的 T0；stop 是"回放到这一刻为止"，不包含之后的 DELETE。
3. **binlog_format 影响**：ROW 记录"每一行被删了什么"，STATEMENT 记录"DELETE 语句本身"，两者都能按时间点恢复，ROW 更精确。

## 证据清单（截图别漏）

| 截图 | 内容 |
|---|---|
| 1 | `SHOW VARIABLES LIKE 'log_bin'` = ON，`SHOW MASTER STATUS` |
| 2 | DELETE 后 `COUNT(*)` = 990000 |
| 3 | 恢复后 `COUNT(*)` = 1000000 |
