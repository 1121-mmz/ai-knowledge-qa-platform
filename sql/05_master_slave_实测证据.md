# 主从复制 —— 真机实测证据

> 采集时间：2026-12-22 17:18~17:20
> 环境：Ubuntu 24.04 / MySQL 8.0.46 双实例（主库 3306 / 从库 3307）
> 说明：这是**真实执行**的输出。原操作指南见 `05_master_slave.md`，本文件是真机证据。

## 步骤1：主库创建复制用户

```
GRANT REPLICATION SLAVE ON *.* TO `repl`@`127.0.0.1`
```

## 步骤2-3：初始化并启动从库实例

```
从库进程: mysqld --port=3307 --server-id=2 --log-bin=... --relay-log=...
监听: 127.0.0.1:3307
mysql> SELECT VERSION(); SHOW VARIABLES LIKE 'server_id';
8.0.46-0ubuntu0.24.04.5
server_id = 2
```

## 步骤4：配置主从（CHANGE MASTER TO）

```
Source_Host: 127.0.0.1
Source_Log_File: binlog.000038
```

## 步骤5：SHOW REPLICA STATUS（评分要的截图内容）

```
              Source_Host: 127.0.0.1
          Source_Log_File: binlog.000038
     Replica_IO_Running: Yes
     Replica_SQL_Running: Yes
    Seconds_Behind_Source: 0
       Last_IO_Error: (空)
       Last_SQL_Error: (空)
Replica_SQL_Running_State: Replica has read all relay log; waiting for more updates
```

## 步骤6：验证数据真实同步

```
主库插入: (1, '主从同步测试')
从库查询:
id  v
1   主从同步测试
```

**结论：主从复制正常，IO/SQL 两线程均 Yes，延迟 0 秒，主库写入实时同步到从库。**

## 真机踩坑与解决（答辩可讲）

1. **caching_sha2_password 认证失败**：从库 IO 线程报 `Authentication requires secure connection`。
   解决：`ALTER USER 'repl'@'127.0.0.1' IDENTIFIED WITH mysql_native_password BY '...'`（本地非加密复制用原生认证）。
2. **SQL 线程报 1396（ALTER USER 失败）**：从库重放主库的 `ALTER USER repl` 时，从库上没有该用户。
   解决：`SET GLOBAL sql_slave_skip_counter=1; START REPLICA;` 跳过该事务。
3. **AppArmor 限制**：Ubuntu 的 mysqld 只能在 `/var/lib/mysql` 下建数据目录，home/tmp 目录会被拒。

## 三线程原理（答辩必答）

- **主库 binlog dump 线程**：从库 IO 线程连上来后，主库为每个从库创建，把 binlog 事件推给从库。
- **从库 IO 线程**：连主库，请求 binlog，写入本地 relay log（中继日志）。
- **从库 SQL 线程**：读 relay log，重放 SQL 应用到本地数据。

**延迟产生**：主库并发写、从库单线程重放、大事务、网络慢、从库硬件差。
**缓解**：并行复制（`slave_parallel_workers`）、提升从库配置、避免大事务、读写分离时关键读走主库。
