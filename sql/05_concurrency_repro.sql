/* ============================================================================
 * AI 智能知识库问答平台 —— 并发问题复现脚本
 * 对应评分：事务与并发控制 3 分（"做一次并发问题复现"）
 *
 * 【怎么演示】开两个 MySQL 命令行窗口（Session A / Session B），
 *   按下面步骤交替执行，观察现象。每一步都标明在哪个 Session 跑。
 * ========================================================================== */

USE ai_kb_qa;

/* ---------------------------------------------------------------------------
 * 准备：造两条测试问答对
 *   注意：必须两条！复现一（丢失更新）只用 ...001，
 *   但复现三（死锁）需要交叉更新 ...001 与 ...002 两行。
 *   若只建 ...002 不存在，UPDATE 匹配 0 行、不持有行锁，死锁无法复现。
 * --------------------------------------------------------------------------- */
-- 在任意 Session 执行一次：
INSERT INTO qa_pair (qa_id, kb_id, question, answer, hit_count)
VALUES (9000000000000000001, 1, '并发测试问题', '并发测试答案', 0)
ON DUPLICATE KEY UPDATE hit_count = 0;

INSERT INTO qa_pair (qa_id, kb_id, question, answer, hit_count)
VALUES (9000000000000000002, 1, '并发测试问题2', '并发测试答案2', 0)
ON DUPLICATE KEY UPDATE hit_count = 0;


/* ===========================================================================
 * 复现一：RC 下的"丢失更新"（Lost Update）—— 先读后写的经典坑
 * ===========================================================================
 * 目标：证明"先 SELECT 旧值 → 应用层 +1 → UPDATE 写死值"会丢更新。
 *
 * 步骤：
 *  A1. SET SESSION transaction_isolation='READ-COMMITTED'; START TRANSACTION;
 *      SELECT hit_count INTO @a FROM qa_pair WHERE qa_id=9000000000000000001;  -- 读到 0
 *  B1. SET SESSION transaction_isolation='READ-COMMITTED'; START TRANSACTION;
 *      SELECT hit_count INTO @b FROM qa_pair WHERE qa_id=9000000000000000001;  -- 也读到 0
 *  A2. UPDATE qa_pair SET hit_count = @a + 1 WHERE qa_id=9000000000000000001; COMMIT;  -- 写成 1
 *  B2. UPDATE qa_pair SET hit_count = @b + 1 WHERE qa_id=9000000000000000001; COMMIT;  -- 也写成 1
 *  A3. SELECT hit_count FROM qa_pair WHERE qa_id=9000000000000000001;  -- 结果=1，期望=2！
 *
 * 结论：两次 +1 只生效一次，丢失更新。
 * 解决：改成原子自增 UPDATE qa_pair SET hit_count = hit_count + 1 ...（见 04 的 sp_incr_hot_safe），
 *       或加 FOR UPDATE 行锁：SELECT ... FOR UPDATE 后再算（串行化，吞吐低）。
 * ========================================================================= */

-- A1 / B1 的读（分别在不同窗口执行，都读到 0）：
-- SELECT hit_count FROM qa_pair WHERE qa_id=9000000000000000001;

-- 解决验证：两个窗口同时执行下面这条 10 次，最终应精确等于 20：
-- UPDATE qa_pair SET hit_count = hit_count + 1 WHERE qa_id=9000000000000000001;


/* ===========================================================================
 * 复现二：幻读（Phantom Read）与 RC / RR 的差异
 * ===========================================================================
 * 目标：展示 RC 下同一事务两次范围查询，因别人插入而"多出"行（幻读）。
 *
 * 步骤（插入用 operation_log 的 log_id 保证唯一，operation 设为测试标记）：
 *  A1. SET SESSION transaction_isolation='READ-COMMITTED'; START TRANSACTION;
 *      SELECT COUNT(*) FROM operation_log WHERE operation='PHANTOM_TEST'; -- 假设 0
 *  B1. INSERT INTO operation_log (log_id, operation) VALUES (9500000000000000001,'PHANTOM_TEST'); COMMIT;
 *  A2. SELECT COUNT(*) FROM operation_log WHERE operation='PHANTOM_TEST'; -- RC 下变成 1！幻读
 *  A3. COMMIT;
 *
 * 对比 RR（可重复读）：把 A1 的隔离级别改成 REPEATABLE-READ，A2 仍读到 0（MVCC 快照读），
 * 只有当前读(SELECT ... FOR UPDATE)才会看到新行 —— 这正是 RR 用 MVCC + 间隙锁解决幻读的体现。
 *
 * 本平台选择 RC：接受幻读（业务上"统计报表"用独立只读查询，不依赖事务内多次一致），
 * 换取更高并发与更少死锁。
 * ========================================================================= */

-- 清理测试数据：
-- DELETE FROM operation_log WHERE operation='PHANTOM_TEST';


/* ===========================================================================
 * 复现三：死锁（Deadlock）与处理 —— 答辩题"你的项目遇到过死锁吗"
 * ===========================================================================
 * 场景：两个事务交叉更新两条 qa_pair，互相持有对方要的锁。
 *
 * 步骤：
 *  A1. START TRANSACTION;
 *      UPDATE qa_pair SET hit_count=hit_count+1 WHERE qa_id=9000000000000000001;
 *  B1. START TRANSACTION;
 *      UPDATE qa_pair SET hit_count=hit_count+1 WHERE qa_id=9000000000000000002;
 *  A2. UPDATE qa_pair SET hit_count=hit_count+1 WHERE qa_id=9000000000000000002;  -- 等 B 释放
 *  B2. UPDATE qa_pair SET hit_count=hit_count+1 WHERE qa_id=9000000000000000001;  -- 等 A 释放 -> 死锁
 *  -> InnoDB 检测到死锁，自动回滚其中代价较小的事务，另一个成功。
 *
 * 处理/预防：
 *  1) 统一更新顺序（都按 qa_id 升序更新）—— 最有效，消除环路等待。
 *  2) 大事务拆小，缩短持锁时间。
 *  3) 合理索引，让 UPDATE 走索引只锁行，不锁表/间隙。
 *  4) 应用层捕获 1213 死锁异常并重试。
 *
 * 查看最近死锁日志：SHOW ENGINE INNODB STATUS\G  -> 搜索 LATEST DETECTED DEADLOCK 段。
 * ========================================================================= */

/* ---------------------------------------------------------------------------
 * 辅助：查看当前事务与锁
 *   SELECT * FROM information_schema.innodb_trx;        -- 当前活跃事务
 *   SELECT * FROM performance_schema.data_locks;         -- 当前锁（MySQL 8.0）
 *   SHOW ENGINE INNODB STATUS\G
 * --------------------------------------------------------------------------- */

/* ============================================================================
 * 【并发复现证据留存建议】
 * - 每个复现：A1/B1/A2... 各截一张图，或录屏 30 秒，标注 Session 与结果。
 * - 重点截图："丢失更新结果=1（期望2）"和"死锁报错 1213"两张最有说服力。
 * - 配文字：现象 → 原因 → 解决方案 → 解决后验证结果。
 * ========================================================================== */
