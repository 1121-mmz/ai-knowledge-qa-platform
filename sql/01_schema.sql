/* ============================================================================
 * AI 智能知识库问答平台 —— 全量建表脚本 (schema.sql)
 * 目标表数：15 张（评分标准"优秀"档要求 12~15 张，ER 设计规范）
 * 数据库  ：MySQL 8.0.27  (utf8mb4 / utf8mb4_0900_ai_ci / InnoDB)
 * 分工     ：tcy（数据库设计 / 调优）
 *
 * 【主键策略总原则】见文件末尾"主键策略说明"，简述如下：
 *   1) 配置/字典类小表 + 强一致关联表 -> 自增 BIGINT（顺序写、索引紧凑）
 *   2) 高并发流水/事实表（消息、日志、会话、分块）-> 雪花 ID BIGINT UNSIGNED
 *      （应用层生成，全局唯一、趋势递增、不暴露业务量、天然支持分库分表）
 *   注意：本项目 全部使用 BIGINT，不使用 UUID/字符串主键 —— 避免 16 字节
 *         聚簇索引带来的二级索引膨胀与随机写导致的页分裂。
 *
 * 【外键策略总原则】（对应答辩题"为什么互联网公司不推荐外键"）
 *   1) 小表/强一致关系（用户角色、标签关联、收藏、反馈、分类）
 *      -> 使用物理外键 + ON DELETE CASCADE，靠数据库保证完整性。
 *   2) 大表/流水表（chat_message / operation_log / document_chunk / qa_pair）
 *      -> 只建逻辑外键（字段 + 索引，不建 FOREIGN KEY 约束），
 *         原因：① 大批量导入时外键逐行校验拖慢性能；② 分库分表后跨库外键
 *         无法建立；③ 级联删除会产生大事务与长锁；完整性由应用层 + 事务保证。
 * ========================================================================== */

DROP DATABASE IF EXISTS ai_kb_qa;
CREATE DATABASE ai_kb_qa
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;
USE ai_kb_qa;

/* ---------------------------------------------------------------------------
 * 一、用户 / 角色域（3 张）—— 满足"3 类角色"要求
 * 角色枚举：ADMIN(系统管理员) / KB_ADMIN(知识库管理员) / USER(普通用户)
 * ------------------------------------------------------------------------- */

-- 1. sys_user 系统用户
-- 主键：自增 BIGINT。理由：单库、数据量小(万级)、顺序插入索引紧凑、便于阅读。
CREATE TABLE sys_user (
  user_id      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID(自增)',
  username     VARCHAR(64)  NOT NULL COMMENT '登录账号',
  password_hash VARCHAR(255) NOT NULL COMMENT '密码哈希(bcrypt)',
  real_name    VARCHAR(64)  DEFAULT NULL COMMENT '真实姓名',
  email        VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
  phone        VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  status       TINYINT      NOT NULL DEFAULT 1 COMMENT '状态:1启用 0禁用',
  deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除:0否 1是',
  created_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  updated_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (user_id),
  UNIQUE KEY uk_user_username (username),
  UNIQUE KEY uk_user_email (email),
  CONSTRAINT chk_user_status  CHECK (status IN (0,1)),
  CONSTRAINT chk_user_deleted CHECK (deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

-- 2. sys_role 角色字典（固定 3 类）
-- 主键：自增 BIGINT；role_code 用 CHECK 约束锁定三类角色。
CREATE TABLE sys_role (
  role_id     BIGINT      NOT NULL AUTO_INCREMENT COMMENT '角色ID(自增)',
  role_code   VARCHAR(32) NOT NULL COMMENT '角色编码:ADMIN/KB_ADMIN/USER',
  role_name   VARCHAR(64) NOT NULL COMMENT '角色名称',
  description VARCHAR(255) DEFAULT NULL COMMENT '角色说明',
  created_at  DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (role_id),
  UNIQUE KEY uk_role_code (role_code),
  CONSTRAINT chk_role_code CHECK (role_code IN ('ADMIN','KB_ADMIN','USER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色字典表(3类角色)';

-- 3. sys_user_role 用户-角色关联
-- 主键：自增 BIGINT；业务上用 (user_id, role_id) 唯一约束防重复授权。
-- 外键：物理外键 + 级联，用户删除时授权关系自动清理（小表，级联代价低）。
CREATE TABLE sys_user_role (
  id        BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID(自增)',
  user_id   BIGINT      NOT NULL COMMENT '用户ID',
  role_id   BIGINT      NOT NULL COMMENT '角色ID',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '授权时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_role (user_id, role_id),
  KEY idx_user_role_role (role_id),
  CONSTRAINT fk_ur_user FOREIGN KEY (user_id) REFERENCES sys_user(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_ur_role FOREIGN KEY (role_id) REFERENCES sys_role(role_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联表';

/* ---------------------------------------------------------------------------
 * 二、知识库域（6 张）
 * ------------------------------------------------------------------------- */

-- 4. knowledge_base 知识库
-- 主键：自增 BIGINT。知识库数量有限(百级)，自增足够。
-- 外键：owner_id 物理外键 RESTRICT —— 有知识库的管理员不允许被直接删除。
CREATE TABLE knowledge_base (
  kb_id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '知识库ID(自增)',
  kb_name     VARCHAR(128) NOT NULL COMMENT '知识库名称',
  description VARCHAR(512) DEFAULT NULL COMMENT '知识库描述',
  owner_id    BIGINT       NOT NULL COMMENT '所属管理员ID',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态:1启用 0停用',
  deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除:0否 1是',
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  updated_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (kb_id),
  UNIQUE KEY uk_kb_name (kb_name),
  KEY idx_kb_owner (owner_id),
  CONSTRAINT chk_kb_status  CHECK (status IN (0,1)),
  CONSTRAINT chk_kb_deleted CHECK (deleted IN (0,1)),
  CONSTRAINT fk_kb_owner FOREIGN KEY (owner_id) REFERENCES sys_user(user_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库表';

-- 5. category 文档分类（支持树形，parent_id 自引用）
-- 主键：自增 BIGINT；同一知识库内分类名唯一。
CREATE TABLE category (
  category_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '分类ID(自增)',
  kb_id       BIGINT       NOT NULL COMMENT '所属知识库ID',
  parent_id   BIGINT       DEFAULT NULL COMMENT '父分类ID(NULL=顶层)',
  category_name VARCHAR(128) NOT NULL COMMENT '分类名称',
  sort_order  INT          NOT NULL DEFAULT 0 COMMENT '排序号',
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (category_id),
  UNIQUE KEY uk_cat_kb_name (kb_id, category_name),
  KEY idx_cat_parent (parent_id),
  CONSTRAINT fk_cat_kb FOREIGN KEY (kb_id) REFERENCES knowledge_base(kb_id) ON DELETE CASCADE,
  CONSTRAINT fk_cat_parent FOREIGN KEY (parent_id) REFERENCES category(category_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档分类表(树形)';

-- 6. tag 标签字典
-- 主键：自增 BIGINT；标签名全局唯一。
CREATE TABLE tag (
  tag_id     BIGINT      NOT NULL AUTO_INCREMENT COMMENT '标签ID(自增)',
  tag_name   VARCHAR(64) NOT NULL COMMENT '标签名称',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (tag_id),
  UNIQUE KEY uk_tag_name (tag_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='标签字典表';

-- 7. document 文档（知识库核心实体，潜在大表）
-- 主键：雪花 ID BIGINT UNSIGNED。理由：文档量大、可能被多库共享、对外暴露 ID
--       不希望泄露业务量；雪花 ID 趋势递增，B+树顺序写，性能优于 UUID。
-- 外键：kb_id/category_id/uploader_id 采用逻辑外键（不建 FK），大表避免
--       级联大事务，完整性由应用层 + 上传事务保证。
-- 注意：此处【故意不建】业务查询索引（如 title 普通索引、kb_id 索引），
--       供 explain_compare.sql 演示"优化前全表扫描"。kb_id 索引在 indexes.sql 建。
CREATE TABLE document (
  doc_id      BIGINT UNSIGNED NOT NULL COMMENT '文档ID(雪花ID,应用层生成)',
  kb_id       BIGINT       NOT NULL COMMENT '所属知识库ID(逻辑外键)',
  category_id BIGINT       DEFAULT NULL COMMENT '所属分类ID(逻辑外键)',
  uploader_id BIGINT       NOT NULL COMMENT '上传人ID(逻辑外键)',
  title       VARCHAR(255) NOT NULL COMMENT '文档标题',
  content     LONGTEXT     NOT NULL COMMENT '文档正文(原始文本)',
  source_type TINYINT      NOT NULL DEFAULT 1 COMMENT '来源:1手动录入 2文件上传 3网页抓取',
  file_size   BIGINT       NOT NULL DEFAULT 0 COMMENT '文件大小(字节)',
  chunk_count INT          NOT NULL DEFAULT 0 COMMENT '分块数量(冗余计数,避免COUNT)',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态:1已发布 0草稿 2处理中 3失败',
  deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除:0否 1是',
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  updated_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (doc_id),
  CONSTRAINT chk_doc_source CHECK (source_type IN (1,2,3)),
  CONSTRAINT chk_doc_status  CHECK (status IN (0,1,2,3)),
  CONSTRAINT chk_doc_deleted CHECK (deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档表(知识库核心)';

-- 8. document_chunk 文档分块（对接向量库，数据量最大的表之一）
-- 主键：雪花 ID。理由：分块量可达千万级，且需与向量库主键对齐。
-- 唯一约束：(doc_id, chunk_index) 保证同一文档分块序号不重复。
-- vector_id：外部向量库(Milvus/Qdrant)中的向量主键，形成"结构数据+向量"映射。
CREATE TABLE document_chunk (
  chunk_id    BIGINT UNSIGNED NOT NULL COMMENT '分块ID(雪花ID,应用层生成)',
  doc_id      BIGINT UNSIGNED NOT NULL COMMENT '所属文档ID(逻辑外键)',
  kb_id       BIGINT       NOT NULL COMMENT '冗余知识库ID(便于按库过滤,空间换时间)',
  chunk_index INT          NOT NULL COMMENT '分块序号(从0开始)',
  content     TEXT         NOT NULL COMMENT '分块文本',
  token_count INT          NOT NULL DEFAULT 0 COMMENT '分块token数',
  vector_id   VARCHAR(64)  DEFAULT NULL COMMENT '向量库中对应ID',
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (chunk_id),
  UNIQUE KEY uk_chunk_doc_idx (doc_id, chunk_index),
  CONSTRAINT chk_chunk_idx CHECK (chunk_index >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档分块表(对接向量库)';

-- 9. document_tag 文档-标签关联
-- 主键：自增 BIGINT；物理外键 + 级联，删除文档/标签时关联关系自动清理。
CREATE TABLE document_tag (
  id        BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID(自增)',
  doc_id    BIGINT UNSIGNED NOT NULL COMMENT '文档ID',
  tag_id    BIGINT NOT NULL COMMENT '标签ID',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_doc_tag (doc_id, tag_id),
  KEY idx_doctag_tag (tag_id),
  CONSTRAINT fk_doctag_doc FOREIGN KEY (doc_id) REFERENCES document(doc_id) ON DELETE CASCADE,
  CONSTRAINT fk_doctag_tag FOREIGN KEY (tag_id) REFERENCES tag(tag_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档标签关联表';

/* ---------------------------------------------------------------------------
 * 三、问答域（3 张）
 * ------------------------------------------------------------------------- */

-- 10. chat_session 会话表（潜在大表）
-- 主键：雪花 ID。理由：会话量大、分库分表友好。
-- 外键：user_id / kb_id 逻辑外键。
-- 注意：【故意不建】(user_id, updated_at) 索引，供 EXPLAIN 演示优化前全表扫描。
CREATE TABLE chat_session (
  session_id  BIGINT UNSIGNED NOT NULL COMMENT '会话ID(雪花ID,应用层生成)',
  user_id     BIGINT       NOT NULL COMMENT '用户ID(逻辑外键)',
  kb_id       BIGINT       DEFAULT NULL COMMENT '关联知识库ID(逻辑外键)',
  title       VARCHAR(255) DEFAULT NULL COMMENT '会话标题(可由首问自动生成)',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态:1正常 0已删除',
  last_active DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '最后活跃时间',
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  updated_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (session_id),
  CONSTRAINT chk_session_status CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='问答会话表';

-- 11. chat_message 聊天消息（数据量主力，目标百万级）
-- 主键：雪花 ID。理由：消息量最大(百万~千万级)、高并发写入，雪花 ID 由应用
--       层生成可避免数据库自增单点瓶颈，且全局唯一便于分表与消息追溯。
-- 外键：session_id 逻辑外键，【故意不建索引】，供 EXPLAIN 演示"按 session
--       拉消息"优化前全表扫描；索引在 indexes.sql 建。
-- role：user/assistant/system 三种消息角色，CHECK 锁定。
CREATE TABLE chat_message (
  message_id   BIGINT UNSIGNED NOT NULL COMMENT '消息ID(雪花ID,应用层生成)',
  session_id   BIGINT UNSIGNED NOT NULL COMMENT '会话ID(逻辑外键)',
  role         VARCHAR(16)  NOT NULL COMMENT '角色:user/assistant/system',
  content      TEXT         NOT NULL COMMENT '消息内容',
  token_count  INT          NOT NULL DEFAULT 0 COMMENT 'token消耗数',
  latency_ms   INT          DEFAULT NULL COMMENT 'AI响应耗时(毫秒)',
  ref_doc_ids  VARCHAR(512) DEFAULT NULL COMMENT '引用文档ID列表(逗号分隔,反范式冗余)',
  created_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (message_id),
  CONSTRAINT chk_msg_role CHECK (role IN ('user','assistant','system'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天消息表(百万级数据主力)';

-- 12. qa_pair 标准问答对（由优秀会话沉淀/人工整理，用于RAG召回评测）
-- 主键：雪花 ID。理由：可复用消息雪花 ID 体系，且问答对可被多知识库引用。
CREATE TABLE qa_pair (
  qa_id       BIGINT UNSIGNED NOT NULL COMMENT '问答对ID(雪花ID,应用层生成)',
  kb_id       BIGINT       NOT NULL COMMENT '所属知识库ID(逻辑外键)',
  question    VARCHAR(1024) NOT NULL COMMENT '标准问题',
  answer      TEXT         NOT NULL COMMENT '标准答案',
  doc_id      BIGINT UNSIGNED DEFAULT NULL COMMENT '来源文档ID(逻辑外键)',
  hit_count   BIGINT       NOT NULL DEFAULT 0 COMMENT '命中次数(热度统计)',
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  updated_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (qa_id),
  CONSTRAINT chk_qa_hit CHECK (hit_count >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='标准问答对表';

/* ---------------------------------------------------------------------------
 * 四、辅助域（3 张）：收藏 / 反馈 / 操作日志
 * ------------------------------------------------------------------------- */

-- 13. favorite 收藏
-- 主键：自增 BIGINT；物理外键级联。同一用户对同一文档只能收藏一次。
CREATE TABLE favorite (
  favorite_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '收藏ID(自增)',
  user_id     BIGINT NOT NULL COMMENT '用户ID',
  doc_id      BIGINT UNSIGNED NOT NULL COMMENT '文档ID',
  created_at  DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '收藏时间',
  PRIMARY KEY (favorite_id),
  UNIQUE KEY uk_fav_user_doc (user_id, doc_id),
  CONSTRAINT fk_fav_user FOREIGN KEY (user_id) REFERENCES sys_user(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_fav_doc  FOREIGN KEY (doc_id)  REFERENCES document(doc_id)  ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文档收藏表';

-- 14. feedback 反馈
-- 主键：自增；物理外键级联；评分 rating 用 CHECK 限定 1~5。
CREATE TABLE feedback (
  feedback_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '反馈ID(自增)',
  user_id     BIGINT NOT NULL COMMENT '用户ID',
  message_id  BIGINT UNSIGNED NOT NULL COMMENT '消息ID',
  rating      TINYINT      NOT NULL COMMENT '评分:1~5',
  comment     VARCHAR(1024) DEFAULT NULL COMMENT '反馈内容',
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '反馈时间',
  PRIMARY KEY (feedback_id),
  KEY idx_fb_message (message_id),
  CONSTRAINT chk_fb_rating CHECK (rating BETWEEN 1 AND 5),
  CONSTRAINT fk_fb_user FOREIGN KEY (user_id) REFERENCES sys_user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='问答反馈表';

-- 15. operation_log 操作日志（数据量主力，目标百万级）
-- 主键：雪花 ID。理由：日志量最大、只追加写，雪花 ID 顺序写减少页分裂。
-- 外键：user_id 逻辑外键，不建 FK。
-- 注意：【故意不建】created_at 索引，供 EXPLAIN 演示"按时间统计"优化前全表扫描。
CREATE TABLE operation_log (
  log_id      BIGINT UNSIGNED NOT NULL COMMENT '日志ID(雪花ID,应用层生成)',
  user_id     BIGINT       DEFAULT NULL COMMENT '操作人ID(逻辑外键,NULL=系统)',
  operation   VARCHAR(64)  NOT NULL COMMENT '操作类型:LOGIN/UPLOAD_DOC/ASK/DELETE_SESSION...',
  target_type VARCHAR(32)  DEFAULT NULL COMMENT '目标对象类型:document/session/qa',
  target_id   VARCHAR(64)  DEFAULT NULL COMMENT '目标对象ID',
  detail      VARCHAR(1024) DEFAULT NULL COMMENT '操作详情(JSON)',
  ip          VARCHAR(64)  DEFAULT NULL COMMENT '客户端IP',
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
  PRIMARY KEY (log_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表(百万级数据主力)';


/* ============================================================================
 * 初始化 3 类角色数据
 * ========================================================================== */
INSERT INTO sys_role (role_code, role_name, description) VALUES
  ('ADMIN',    '系统管理员',   '管理用户、角色与全局配置'),
  ('KB_ADMIN', '知识库管理员', '创建/维护知识库、文档与分类'),
  ('USER',     '普通用户',     '提问、查看文档、收藏与反馈');


/* ============================================================================
 * 主键策略说明（答辩可直接用）
 * ----------------------------------------------------------------------------
 * Q: 自增主键 vs UUID vs 雪花 ID，你怎么选？
 * A: 本项目按表"角色"分层选型：
 *    (1) 字典/配置/关联小表(sys_user/sys_role/category/tag/...) —— 自增 BIGINT。
 *        优点：8 字节、顺序写、页分裂少、索引紧凑、 humans 可读；缺点：分库分表
 *        后不同库会冲突、可猜测业务量。这些表数据量小且不拆分，自增最合适。
 *    (2) 流水/事实大表(chat_message/operation_log/chat_session/document_chunk/
 *        document/qa_pair) —— 雪花 ID(64 位 BIGINT)。结构 = 时间戳 + 机器号 +
 *        序列号，全局唯一、趋势递增(B+树顺序写)、不泄露业务量、天然支持分库分表。
 *    (3) 为什么不用 UUID：UUID 是 36 字符/16 字节，作为聚簇索引会让所有二级
 *        索引都携带一份主键，索引体积翻倍；且无序写入造成随机 IO 与页分裂。
 *        雪花 ID 兼具"全局唯一"和"趋势递增"，是二者的折中最优解。
 *    落地：雪花 ID 由 Java 应用层(如 Hutool 的 IdUtil.getSnowflake())生成，
 *          MySQL 侧只负责 BIGINT UNSIGNED 存储 —— 避免数据库单点自增瓶颈。
 * ========================================================================== */
