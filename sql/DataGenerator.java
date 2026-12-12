import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/**
 * 100 万级数据生成器（Java 多线程 + JDBC 批量插入）—— 对齐tcy的 ai_kb_qa schema
 *
 * 依赖：MySQL Connector/J（8.0.x 任意版本）
 *   https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.0.33/mysql-connector-j-8.0.33.jar
 *
 * 编译 / 运行（jar 与本文件同目录，且已先执行 01_schema.sql 建库建表）：
 *   javac -encoding UTF-8 -cp mysql-connector-j-8.0.33.jar DataGenerator.java
 *   java  -cp .;mysql-connector-j-8.0.33.jar DataGenerator [url] [user] [pass] [sessions] [msgPer] [opLogs] [threads] [batch]
 *
 * 默认：root/123456，20000 会话 × 50 消息 = 100 万消息 + 20 万日志 + 1000 文档 + 1000 问答对
 * 主键：大表雪花式大整数，前缀与tcy的 seed 一致（会话7000.. 消息6000.. 日志4000.. 文档8000.. 分块8100.. 问答5000..）
 */
public class DataGenerator {

    static String URL, USER, PASS;
    static int SESSIONS, MSG_PER, OPLOGS, THREADS, BATCH;
    static final int USERS = 1000, KBS = 10, DOCS = 1000, CHUNKS = 3000, QA = 1000;

    public static void main(String[] args) throws Exception {
        URL  = arg(args, 0, "jdbc:mysql://127.0.0.1:3306/ai_kb_qa"
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai"
                + "&rewriteBatchedStatements=true&characterEncoding=utf8");
        USER = arg(args, 1, "root");
        PASS = arg(args, 2, "123456");
        SESSIONS = Integer.parseInt(arg(args, 3, "20000"));
        MSG_PER  = Integer.parseInt(arg(args, 4, "50"));
        OPLOGS   = Integer.parseInt(arg(args, 5, "200000"));
        THREADS  = Integer.parseInt(arg(args, 6, "8"));
        BATCH    = Integer.parseInt(arg(args, 7, "5000"));

        Class.forName("com.mysql.cj.jdbc.Driver");
        long totalMsg = (long) SESSIONS * MSG_PER;
        System.out.printf("== 目标：会话 %d x %d = %d 消息 + %d 日志 + %d 文档 + %d 问答对，线程 %d ==%n",
                SESSIONS, MSG_PER, totalMsg, OPLOGS, DOCS, QA, THREADS);

        long t0 = System.currentTimeMillis();
        clearAll();

        genUsers();
        genKnowledgeBases();
        genDocuments();
        genSessions();
        genMessages();
        genOpLogs();
        genQaPairs();

        System.out.printf("== 生成完成，总耗时 %.1f 秒 ==%n", (System.currentTimeMillis() - t0) / 1000.0);

        try (Connection c = conn()) {
            count(c, "sys_user"); count(c, "document"); count(c, "document_chunk");
            count(c, "chat_session"); count(c, "chat_message");
            count(c, "operation_log"); count(c, "qa_pair");
        }
    }

    static String arg(String[] a, int i, String def) { return a.length > i ? a[i] : def; }
    static Connection conn() throws SQLException { return DriverManager.getConnection(URL, USER, PASS); }
    static void stmt(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement()) { s.execute(sql); }
    }
    static void count(Connection c, String table) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
            r.next();
            System.out.printf("  %-15s COUNT(*) = %d%n", table, r.getLong(1));
        }
    }

    static void clearAll() throws Exception {
        String[] tables = {"feedback", "favorite", "document_tag", "document_chunk",
                "chat_message", "operation_log", "qa_pair", "chat_session",
                "document", "category", "knowledge_base", "sys_user_role", "sys_user", "tag"};
        try (Connection c = conn()) {
            stmt(c, "SET FOREIGN_KEY_CHECKS=0");
            for (String t : tables) stmt(c, "DELETE FROM " + t);
            stmt(c, "SET FOREIGN_KEY_CHECKS=1");
        }
        System.out.println("  [ok] 旧数据已清空");
    }

    interface Job { void run(Connection c, int start, int end) throws Exception; }

    /** 把 [1,total] 切成 THREADS 段并发执行，每段独立连接、批量提交 */
    static void parallel(String name, int total, Job job) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        List<Future<?>> fs = new ArrayList<>();
        int per = Math.max(1, (total + THREADS - 1) / THREADS);
        for (int start = 1; start <= total; start += per) {
            final int s = start, e = Math.min(total, start + per - 1);
            fs.add(pool.submit(() -> {
                try (Connection c = conn()) {
                    c.setAutoCommit(false);
                    job.run(c, s, e);
                    c.commit();
                } catch (Exception ex) { throw new RuntimeException(name + " 段[" + s + "," + e + "]失败", ex); }
            }));
        }
        for (Future<?> f : fs) f.get();
        pool.shutdown();
        System.out.println("  [ok] " + name + " 完成：" + total);
    }

    static void genUsers() throws Exception {
        parallel("sys_user", USERS, (c, s, e) -> {
            String sql = "INSERT INTO sys_user (user_id,username,password_hash,real_name) VALUES (?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int n = 0;
                for (int i = s; i <= e; i++) {
                    ps.setLong(1, i); ps.setString(2, "user" + i);
                    ps.setString(3, "$2a$10$xxx"); ps.setString(4, "用户" + i);
                    ps.addBatch();
                    if (++n % BATCH == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
        });
    }

    static void genKnowledgeBases() throws Exception {
        parallel("knowledge_base", KBS, (c, s, e) -> {
            String sql = "INSERT INTO knowledge_base (kb_id,kb_name,owner_id) VALUES (?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int n = 0;
                for (int i = s; i <= e; i++) {
                    ps.setLong(1, i); ps.setString(2, "知识库" + i); ps.setLong(3, (i - 1) % USERS + 1);
                    ps.addBatch();
                    if (++n % BATCH == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
        });
    }

    static void genDocuments() throws Exception {
        parallel("document", DOCS, (c, s, e) -> {
            String sql = "INSERT INTO document (doc_id,kb_id,uploader_id,title,content,chunk_count) VALUES (?,?,?,?,?,3)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int n = 0;
                for (int i = s; i <= e; i++) {
                    ps.setLong(1, 8000000000000000000L + i);
                    ps.setLong(2, (i - 1) % KBS + 1);
                    ps.setLong(3, (i - 1) % USERS + 1);
                    ps.setString(4, "文档" + i);
                    ps.setString(5, "这是第" + i + "篇文档的正文内容，用于知识库问答检索。");
                    ps.addBatch();
                    if (++n % BATCH == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
        });
        parallel("document_chunk", CHUNKS, (c, s, e) -> {
            String sql = "INSERT INTO document_chunk (chunk_id,doc_id,kb_id,chunk_index,content,token_count) VALUES (?,?,?,?,?,128)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int n = 0;
                for (int i = s; i <= e; i++) {
                    ps.setLong(1, 8100000000000000000L + i);
                    ps.setLong(2, 8000000000000000000L + (i - 1) / 3 + 1);
                    ps.setLong(3, ((i - 1) / 3) % KBS + 1);
                    ps.setInt(4, (i - 1) % 3);
                    ps.setString(5, "分块内容-" + i);
                    ps.addBatch();
                    if (++n % BATCH == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
        });
    }

    static void genSessions() throws Exception {
        parallel("chat_session", SESSIONS, (c, s, e) -> {
            String sql = "INSERT INTO chat_session (session_id,user_id,kb_id,title,status,last_active) VALUES (?,?,?,?,1,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int n = 0; LocalDateTime now = LocalDateTime.now();
                for (int i = s; i <= e; i++) {
                    ps.setLong(1, 7000000000000000000L + i);
                    ps.setLong(2, (i - 1) % USERS + 1);
                    ps.setLong(3, (i - 1) % KBS + 1);
                    ps.setString(4, "会话" + i);
                    ps.setTimestamp(5, Timestamp.valueOf(now.minusDays(i % 30)));
                    ps.addBatch();
                    if (++n % BATCH == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
        });
    }

    static void genMessages() throws Exception {
        int total = (int) ((long) SESSIONS * MSG_PER);
        parallel("chat_message", total, (c, s, e) -> {
            String sql = "INSERT INTO chat_message (message_id,session_id,role,content,token_count,ref_doc_ids,created_at) VALUES (?,?,?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int n = 0; LocalDateTime now = LocalDateTime.now();
                for (int i = s; i <= e; i++) {
                    ps.setLong(1, 6000000000000000000L + i);
                    ps.setLong(2, 7000000000000000000L + (i - 1L) / MSG_PER + 1);
                    ps.setString(3, (i % 2 == 1) ? "user" : "assistant");
                    ps.setString(4, "消息内容-" + i);
                    ps.setInt(5, i % 512 + 1);
                    if (i % 7 == 0) ps.setString(6, String.valueOf(8000000000000000000L + (i % DOCS) + 1));
                    else ps.setNull(6, Types.VARCHAR);
                    ps.setTimestamp(7, Timestamp.valueOf(now.minusDays(i % 30)));
                    ps.addBatch();
                    if (++n % BATCH == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
        });
    }

    static void genOpLogs() throws Exception {
        String[] ops     = {"LOGIN", "UPLOAD_DOC", "ASK", "DELETE_SESSION", "DOWNLOAD"};
        String[] targets = {"system", "document", "qa", "session", "document"};
        parallel("operation_log", OPLOGS, (c, s, e) -> {
            String sql = "INSERT INTO operation_log (log_id,user_id,operation,target_type,target_id,detail,ip,created_at) VALUES (?,?,?,?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int n = 0; LocalDateTime now = LocalDateTime.now();
                for (int i = s; i <= e; i++) {
                    int k = i % 5;
                    long target = 0;
                    switch (k) {
                        case 1: case 4: target = 8000000000000000000L + (i % DOCS) + 1; break; // document
                        case 2: target = 5000000000000000000L + (i % QA) + 1; break;          // qa
                        case 3: target = 7000000000000000000L + (i % SESSIONS) + 1; break;    // session
                        default: target = 0;
                    }
                    ps.setLong(1, 4000000000000000000L + i);
                    ps.setLong(2, (i - 1) % USERS + 1);
                    ps.setString(3, ops[k]);
                    ps.setString(4, targets[k]);
                    if (k == 0) ps.setNull(5, Types.VARCHAR); else ps.setString(5, String.valueOf(target));
                    ps.setString(6, "操作详情-" + i);
                    ps.setString(7, "192.168.1." + (i % 255));
                    ps.setTimestamp(8, Timestamp.valueOf(now.minusDays(i % 30)));
                    ps.addBatch();
                    if (++n % BATCH == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
        });
    }

    static void genQaPairs() throws Exception {
        parallel("qa_pair", QA, (c, s, e) -> {
            String sql = "INSERT INTO qa_pair (qa_id,kb_id,question,answer,hit_count) VALUES (?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int n = 0;
                for (int i = s; i <= e; i++) {
                    ps.setLong(1, 5000000000000000000L + i);
                    ps.setLong(2, (i - 1) % KBS + 1);
                    ps.setString(3, "问题" + i + "：如何使用知识库？");
                    ps.setString(4, "答案" + i + "：上传文档后系统自动分块并建立向量索引，即可问答。");
                    ps.setInt(5, i % 100);
                    ps.addBatch();
                    if (++n % BATCH == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
        });
    }
}
