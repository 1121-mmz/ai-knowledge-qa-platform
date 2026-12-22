# binlog 恢复演练 —— 真机实测证据

> 采集时间：2026-12-22 17:13~17:15
> 环境：Ubuntu 24.04 / MySQL 8.0.46（虚拟机 192.168.159.128）
> 说明：这是**真实执行**的输出，不是模板。原操作指南见 `04_binlog_recovery.md`，
> 本文件是补充的真机证据。演练使用独立库 `db_recovery_demo`，不碰任何业务数据。

## 步骤1：确认 binlog 已开启

```
Variable_name      Value
log_bin            ON
binlog_format      ROW
File        Position
binlog.000038   157
```

## 步骤2：建演练库并造 1000 条数据

```
rows_before_delete
1000
```

## 步骤3：记录删除前的 binlog 位置

```
File        Position
binlog.000038   17108
```

## 步骤4：故意删除一批数据

```
DELETE FROM chat_message WHERE id > 900;
rows_after_delete
900
```

## 步骤5：当前 binlog 位置（删除后）

```
File        Position
binlog.000038   19019
```

## 步骤6：用 mysqlbinlog 按位置恢复到删除前

```
binlog文件: /var/lib/mysql/binlog.000038
$ mysqlbinlog --stop-position=17108 binlog.000038 | mysql
```

## 步骤7：验证恢复成功

```
rows_after_recover
1000
MIN(id)  MAX(id)
1        1000
```

**结论：误删 100 条后，用 mysqlbinlog 按 position 恢复到删除前，数据从 0 恢复至 1000 条（id 1~1000），恢复成功。**

## 三个必答点（答辩可讲）

1. **binlog 三种格式**：STATEMENT（记 SQL，体积小但函数/随机不一致）、ROW（记行变化，安全但体积大，本项目用这个）、MIXED（混合）。
2. **恢复流程**：确认 binlog 开启 → 备份 → 误删 → 定位删除时间点/position → `mysqlbinlog --stop-datetime/--stop-position` 导出 → 回放 → 验证行数。
3. **为什么用 position 而非时间点**：同一秒可能有多条事件，position 更精确；生产建议配合 GTID。
