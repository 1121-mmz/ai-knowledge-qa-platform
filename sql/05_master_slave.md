# 主从复制 / 读写分离（对应 2 分）—— 数据库 ai_kb_qa

目标：本地搭一主一从，`SHOW REPLICA STATUS` 正常，讲清"三线程"原理与延迟处理。

你 12-07 已经初始化过从库数据目录 `E:\mysql-8.0.39\slave_data`（里面有 relay-bin），架子搭过一半，下面按完整步骤来，能复用的直接复用。

---

## 一、架构与端口

| 角色 | 端口 | server-id | 数据目录 |
|---|---|---|---|
| 主库 Master | 3306 | 1 | `E:\mysql-8.0.39\data` |
| 从库 Slave  | 3307 | 2 | `E:\mysql-8.0.39\slave_data` |

MySQL 8.0 语法：主从复制用 `REPLICA` / `REPLICATION SOURCE`（老版本 `SLAVE`/`MASTER` 仍兼容）。

---

## 二、配置主库（Master）

主库 binlog 已开。确认 `my.ini` 里这几行（没有就补）：

```ini
[mysqld]
server-id=1
log-bin=binlog
binlog_format=ROW
gtid_mode=ON
enforce_gtid_consistency=ON
```

创建复制专用账号：

```sql
CREATE USER 'repl'@'%' IDENTIFIED BY 'repl123456';
GRANT REPLICATION SLAVE ON *.* TO 'repl'@'%';
FLUSH PRIVILEGES;
SHOW MASTER STATUS;      -- 记下 File 和 Position（从库要用）
```

## 三、配置并启动从库（Slave，端口 3307）

从库单独一个 `my.ini`（如 `E:\mysql-8.0.39\slave_data\my.ini`）：

```ini
[mysqld]
server-id=2
port=3307
basedir=E:/mysql-8.0.39
datadir=E:/mysql-8.0.39/slave_data
relay-log=relay-bin
log-bin=mysql-slave-bin
read_only=1
```

初始化从库（第一次才需要，之前初始化过可跳过）：

```bash
mysqld --defaults-file=E:/mysql-8.0.39/slave_data/my.ini --initialize-insecure
```

启动从库（开个新终端前台跑）：

```bash
mysqld --defaults-file=E:/mysql-8.0.39/slave_data/my.ini
```

连接从库，指定主库：

```sql
mysql -h127.0.0.1 -P3307 -uroot

CHANGE REPLICATION SOURCE TO
  SOURCE_HOST='127.0.0.1',
  SOURCE_PORT=3306,
  SOURCE_USER='repl',
  SOURCE_PASSWORD='repl123456',
  SOURCE_LOG_FILE='binlog.000038',      -- 用上面 SHOW MASTER STATUS 的值
  SOURCE_LOG_POS=4;

START REPLICA;
SHOW REPLICA STATUS\G;   -- 截图：Slave_IO_Running=Yes, Slave_SQL_Running=Yes
```

> 若主库开了 GTID，从库只需：
> `CHANGE REPLICATION SOURCE TO SOURCE_HOST='127.0.0.1', SOURCE_USER='repl', SOURCE_PASSWORD='repl123456', SOURCE_AUTO_POSITION=1;`

## 四、验证主从同步

```sql
-- 主库（3306）写一条（chat_session.user_id 非空，需带上）
INSERT INTO chat_session (session_id, user_id, title) VALUES (7999999999999999999, 1, '主从验证');

-- 从库（3307）应能查到
SELECT * FROM chat_session WHERE session_id = 7999999999999999999;
```

---

## 五、三线程原理（必背，这是 2 分里的"讲"）

复制本质是"主库把 binlog 变更同步给从库重放"，涉及 **三个线程**：

| 线程 | 在哪 | 作用 |
|---|---|---|
| **Binlog Dump 线程** | 主库 | 主库为**每个从库**各开一个 dump 线程，读 binlog 里的变更事件推给从库 |
| **I/O 线程** | 从库 | 连接主库，接收 dump 发来的事件，写进本地 **relay log（中继日志）** |
| **SQL 线程** | 从库 | 读 relay log 的事件并**重放**，应用到本地库 |

一句话：**主库 dump 线程"读 binlog 发出去"→ 从库 I/O 线程"收进来写 relay log"→ 从库 SQL 线程"从 relay log 拿出来执行"**。

> 加分：从库 SQL 线程默认单线程回放，5.7+ 可用 `replica_parallel_workers`（并行复制）开多个 worker。

## 六、延迟处理（"讲"的第二半）

延迟看 `SHOW REPLICA STATUS` 里的 **`Seconds_Behind_Master`**。

**原因**：SQL 线程单线程回放慢；大事务/慢 SQL；主库写入压力大；网络带宽不够。

**处理**：
1. 开并行复制：`replica_parallel_workers=4`、`replica_parallel_type=LOGICAL_CLOCK`；
2. 拆大事务、给热点表加索引，降低单事务回放耗时；
3. 提升网络/磁盘；
4. 强一致场景用**半同步复制**（semi-sync），保证至少一个从库收到后才返回。

---

## 证据清单（截图别漏）

| 截图 | 内容 |
|---|---|
| 1 | 主库 `SHOW MASTER STATUS` |
| 2 | 从库 `SHOW REPLICA STATUS\G`（IO/SQL 都是 Yes） |
| 3 | 主库写入 → 从库查到，证明同步生效 |
