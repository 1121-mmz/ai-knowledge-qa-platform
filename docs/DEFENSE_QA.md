# 答辩问答准备（tcy：数据库设计/调优）

> 对齐评分标准第八部分"答辩随机题库"，只整理与你分工（索引/事务/主键约束）相关的题。
> 答题模板：**结论 → 原理 → 结合本项目**。老师最看重"结合本项目"，只答课本定义按半分计。

## 存储引擎与执行机制

**Q: InnoDB 与 MyISAM 的区别？你的项目为什么选 InnoDB？**
- 结论：本平台全部用 InnoDB。
- 原理：InnoDB 支持事务(ACID)、行级锁、MVCC、崩溃恢复；MyISAM 只有表锁、无事务、不支持外键。
- 结合：问答平台的消息写入是高并发（T3 问答落库事务），用行锁才能支撑多人同时提问；文档上传要事务原子性，MyISAM 做不到。

**Q: 一条 SQL 经历哪些阶段？Buffer Pool 作用？**
- 结论：连接器 → 分析器 → 优化器 → 执行器 → 存储引擎。
- 原理：Buffer Pool 是 InnoDB 的内存缓冲池，缓存数据页/索引页，命中则免磁盘 IO；change buffer 缓存二级索引的变更，减少随机 IO。
- 结合：本平台 chat_message 百万级，热点会话的消息页常驻 Buffer Pool，按 session 拉消息才能毫秒级。

## 索引技术（重点，5 分）

**Q: 为什么索引用 B+ 树而不是 B 树或哈希？**
- 结论：B+ 树适合范围查询 + 磁盘友好。
- 原理：B+ 树非叶子节点只存索引不存数据 → 单节点能存更多键、树更矮（3~4 层存千万级）；叶子节点双向链表 → 范围扫描高效；哈希只支持等值、不支持范围与排序。
- 结合：本平台"按时间统计"用 B+ 树范围扫描 created_at；哈希索引无法做 BETWEEN。

**Q: 聚簇索引 vs 二级索引？什么是回表？如何避免？**
- 结论：InnoDB 主键即聚簇索引，叶子存整行；二级索引叶子存主键值。
- 原理：用二级索引查到主键后，再回聚簇索引取整行 = 回表，多一次 IO。
- 结合：本平台 Q1' 用覆盖索引 `idx_msg_session_cover(session_id, created_at, role, message_id)`，只查这几列时 Extra=Using index，免回表。

**Q: 什么是最左前缀原则？举例你的索引设计。**
- 结论：复合索引 (a,b,c) 必须从 a 开始连续使用才能命中。
- 结合：`idx_session_user_time(user_id, status, updated_at)` —— WHERE user_id=? AND status=? 用到前两列，ORDER BY updated_at 用第三列；若只写 WHERE status=? 则索引失效。

**Q: 列举 3 种索引失效场景，你项目如何避免？**
1. 列上用函数：`WHERE DATE(created_at)='2026-12-01'` → 改成范围 `created_at>=... AND <...`（03 文件有反例截图）。
2. LIKE 前置 %：`LIKE '%知识库%'` → 改用全文索引 MATCH...AGAINST（ngram）。
3. 复合索引不满足最左前缀 / 隐式类型转换。
- 结合：这三种在本项目都有对照片段，老师问的时候直接指 03_explain_compare.sql。

**Q: 覆盖索引是什么？你哪条查询用到了？**
- 结论：查询列都在索引里，无需回表，Extra 显示 Using index。
- 结合：`idx_log_created_at` 统计每日操作量时，索引列 created_at 已覆盖分组字段；`idx_msg_session_cover` 查消息列表三列免回表。

## SQL 优化

**Q: EXPLAIN 各字段？如何判断走没走索引？**
- 结论：看 type（ALL=全表最差，ref/range=走索引）、key（实际索引名，NULL=没用）、rows（扫描行数）、Extra（Using index 好，Using filesort/temporary 差）。
- 结合：优化前 type=ALL/key=NULL/rows=百万；优化后 type=ref/key=idx_msg_session_time/rows=几十。

**Q: 深分页 LIMIT 1000000,10 如何优化？**
- 结论：用游标（书签）分页代替 OFFSET。
- 结合：本平台消息 id 是雪花 ID 趋势递增，`WHERE message_id < :lastId ORDER BY message_id DESC LIMIT 10` 走主键 range，扫 10 行而非 100 万行。

**Q: 你优化过最慢的 SQL？优化前后计划变化？**
- 结合（背这个案例）：按 session 拉消息。优化前 `WHERE session_id=? ORDER BY created_at DESC` 全表扫描 + filesort（type=ALL, rows=100万）；建 `(session_id, created_at DESC)` 后变 type=ref, rows=几十, 无 filesort。

## 事务与并发（3 分）

**Q: ACID 如何实现？redo/undo log 作用？**
- 结论：A 靠 undo log，D 靠 redo log，I 靠锁+MVCC，C 由前三者+约束保证。
- 结合：T1 上传文档事务回滚时靠 undo log 撤销已写的分块。

**Q: 四种隔离级别解决什么？MySQL 默认？**
- 结论：RU 脏读、RC 防脏读、RR 防不可重复读、Serializable 防幻读；MySQL 默认 RR。
- 结合：本平台选 RC，因为高并发问答要减少间隙锁死锁，且业务不依赖事务内可重复读。

**Q: MVCC / ReadView 如何判断可见性？**
- 结合：RC 每条 SELECT 生成新 ReadView（能读到别人刚提交）；RR 复用快照。靠 undo log 版本链 + trx_id 比较判断行是否可见。

**Q: 幻读如何产生？InnoDB 如何解决？**
- 结论：同一事务两次范围查询间，其他事务插入新行导致"多出"行。
- 结合：RR 下 MVCC 快照读 + 当前读加间隙锁解决；本平台选 RC 接受幻读，统计查询独立执行不依赖事务一致性。

**Q: 行锁/表锁/间隙锁/意向锁区别？遇到过死锁吗？**
- 结合：复现三演示了两事务交叉更新 qa_pair 的死锁（错误 1213）；预防靠统一按 qa_id 升序更新 + 索引避免锁表 + 应用层重试。

**Q: 你项目哪些业务用了事务？为什么选这个隔离级别？**
- 结合：T1 上传文档、T2 删除会话、T3 问答落库、T4 热度统计（见 04_transactions.sql）；选 RC 理由见 TRANSACTION.md。

## 主键 / 外键与设计（2 分）

**Q: 自增主键 vs UUID 优缺点？你如何选择？**
- 结合：小表自增（顺序写、紧凑、可读）；大表雪花 ID（全局唯一、趋势递增、分库分表友好、不泄露业务量）；不用 UUID 因其 16 字节让二级索引膨胀 + 随机写页分裂。

**Q: 为什么互联网公司不推荐外键？你怎么看？**
- 结合：本平台折中处理 —— 小表（用户角色、标签关联、收藏反馈）用物理外键+级联保证一致性；大表（消息、日志、分块）用逻辑外键，因为大批量导入外键校验拖性能、分库分表后跨库外键无法建立、级联删除产生大事务。完整性由应用层+事务兜底。

**Q: 范式与反范式取舍？你的表里有反范式吗？**
- 结合：有三处反范式 —— document.chunk_count 冗余计数（免 COUNT）、document_chunk.kb_id 冗余（按库过滤免 JOIN）、chat_message.ref_doc_ids 冗余引用文档。用空间换读性能，写时靠事务维护一致性。

## 项目相关

**Q: 画核心表 ER，说明主外键与级联策略。**
- 结合：直接展示 docs/ER_DIAGRAM.md 的 Mermaid 图，重点讲 4 个域 + 物理/逻辑外键取舍。

**Q: 数据量再涨 10 倍，哪里先出问题？怎么解决？**
- 结合：chat_message 千万级时单表索引变大、写入热点集中。方案：按 session_id 哈希分表 / 按时间分区；冷热分离（历史消息归档）；Elasticsearch 承担全文检索；Redis 缓存热点会话。
