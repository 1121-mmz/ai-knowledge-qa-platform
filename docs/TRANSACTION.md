# 事务与并发控制设计说明（tcy）

> 对应评分：事务与并发控制 3 分
> 要求：关键业务使用事务 + 隔离级别选择理由 + 做一次并发问题复现

## 一、为什么这些业务必须用事务

| 事务 | 涉及表 | 不用的后果 |
|------|--------|-----------|
| T1 上传文档 | document + document_chunk + document_tag + operation_log | 文档写成功但分块失败 → 用户看到空文档，RAG 检索不到内容（脏数据） |
| T2 删除会话 | chat_session + chat_message + feedback + operation_log | 会话删了消息还在 → 孤儿消息，磁盘泄漏、统计失真 |
| T3 问答落库 | chat_message + chat_session(last_active) + operation_log + qa_pair(hit_count) | 回答存了但会话活跃时间没更新 → 会话列表排序错乱 |
| T4 热度统计 | qa_pair | 先读后写并发 → 丢失更新，热度少算 |

每个事务都用 `DECLARE EXIT HANDLER FOR SQLEXCEPTION { ROLLBACK; RESIGNAL; }` 保证任一环节失败整体回滚，异常抛给应用层。

## 二、隔离级别选择：READ COMMITTED（RC）

### 四种隔离级别对照

| 级别 | 脏读 | 不可重复读 | 幻读 | 并发性能 |
|------|------|-----------|------|---------|
| READ UNCOMMITTED | 有 | 有 | 有 | 最高 |
| READ COMMITTED | 无 | 有 | 有 | 高 |
| REPEATABLE READ（MySQL 默认） | 无 | 无 | 基本无(MVCC+间隙锁) | 中 |
| SERIALIZABLE | 无 | 无 | 无 | 最低 |

### 本平台为什么选 RC

1. **业务是读多写少 + 单次查询消费**：消息列表、会话列表、文档搜索都是"查一次就渲染"，不需要同一事务内多次查询结果完全一致，因此接受"不可重复读"。
2. **RC 并发更高**：RC 只在 UPDATE/DELETE 时锁匹配行，基本不用间隙锁；RR 的范围查询会加间隙锁，高并发问答写入时死锁概率显著更高。
3. **幻读可接受**：统计类查询（如每日消息量）是独立只读 SQL，不放在需要严格一致的事务里；即便幻读也不影响业务正确性。
4. **需要强一致时用显式锁**：涉及金额/状态流转的写操作用 `SELECT ... FOR UPDATE` 加行锁，或用原子 UPDATE，弥补 RC 隔离强度的不足。

> 设置方式：`SET GLOBAL transaction_isolation = 'READ-COMMITTED';`（需重启会话生效）
> 查看：`SELECT @@transaction_isolation;`

## 三、并发问题复现（怎么演示给老师看）

详见 `sql/05_concurrency_repro.sql`，包含三个复现：

### 复现一：丢失更新（Lost Update）
- 两个事务都先 SELECT 读到 hit_count=0，各自 +1 后写回 → 最终=1 而非 2。
- **解决**：`UPDATE ... SET hit_count = hit_count + 1`（数据库层面原子自增），或 `SELECT ... FOR UPDATE` 加行锁。

### 复现二：幻读（Phantom Read）
- RC 下同一事务两次范围 COUNT，中间另一事务插入并提交 → 第二次多出一行。
- 对比 RR：MVCC 快照读两次一致。**本平台选 RC 并接受幻读**，因为统计查询不依赖事务内一致性。

### 复现三：死锁（Deadlock）
- 两事务交叉更新两条 qa_pair，互相等待对方持有的行锁 → InnoDB 抛 1213 自动回滚代价小的一方。
- **预防**：统一更新顺序（按 qa_id 升序）、大事务拆小、索引避免锁升级、应用层捕获 1213 重试。

## 四、ACID 落地原理（答辩高频）

- **A 原子性**：undo log 记录反向操作，ROLLBACK 时按 undo log 恢复。
- **I 隔离性**：锁（行锁/间隙锁/意向锁）+ MVCC（ReadView + undo log 版本链）。
- **D 持久性**：redo log（WAL），提交先写 redo，宕机后重放。
- **C 一致性**：A/I/D 共同达成，外加唯一约束 / CHECK / 外键兜底。

## 五、MVCC 可见性（RR 与 RC 区别的本质）

- 每行有隐藏列：DB_TRX_ID（最后修改事务）、DB_ROLL_PTR（指向 undo log 版本链）。
- ReadView 四个字段：m_ids（活跃事务集合）、min_trx_id、max_trx_id、creator_trx_id。
- **RC**：每条 SELECT 都生成新 ReadView → 能看到别人刚提交的数据（不可重复读）。
- **RR**：事务第一次快照读生成 ReadView，后续复用 → 多次读一致（可重复读）。
- 当前读（SELECT ... FOR UPDATE / UPDATE）读最新版本，配合行锁，是 RR 解决幻读的关键。
