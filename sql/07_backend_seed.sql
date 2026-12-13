-- Java 后端联调种子数据（可重复执行）
-- 前置：01_schema.sql + 06_backend_workflow_patch.sql
-- 说明：全部为演示数据，不对应真实个人信息。

USE ai_kb_qa;

INSERT IGNORE INTO sys_role (role_id, role_code, role_name, description) VALUES
    (1, 'ADMIN', '系统管理员', '管理用户、角色与全局配置'),
    (2, 'KB_ADMIN', '知识库管理员', '创建/维护知识库、文档与分类'),
    (3, 'USER', '普通用户', '提问、查看文档、收藏与反馈');

INSERT INTO sys_user
    (user_id, username, password_hash, real_name, email, phone, status, deleted)
VALUES
    (9001, 'admin_demo', '$2b$10$5M.nrrAeHff94YWNGkDHxuTAIXB7awHj92/qHId2zGYooMvAxDcg6', '演示管理员', 'admin@example.com', '13800009001', 1, 0),
    (9002, 'kbadmin_demo', '$2b$10$zkt7fs77TKp70GC/FyZzAOU91zgTRkV.Z/Yxem/Ic5RdkrkMaa08q', '演示知识库管理员', 'kbadmin@example.com', '13800009002', 1, 0),
    (9003, 'user_demo', '$2b$10$u73dO/KoMdG.B.vMdGbN2OcBFJeZQ1NuqzTsSelsVwS62BfxFErSq', '演示普通用户', 'user@example.com', '13800009003', 1, 0),
    (9004, 'student04', '$2b$10$u73dO/KoMdG.B.vMdGbN2OcBFJeZQ1NuqzTsSelsVwS62BfxFErSq', '学生04', 'student04@example.com', '13800009004', 1, 0),
    (9005, 'student05', '$2b$10$u73dO/KoMdG.B.vMdGbN2OcBFJeZQ1NuqzTsSelsVwS62BfxFErSq', '学生05', 'student05@example.com', '13800009005', 1, 0),
    (9006, 'student06', '$2b$10$u73dO/KoMdG.B.vMdGbN2OcBFJeZQ1NuqzTsSelsVwS62BfxFErSq', '学生06', 'student06@example.com', '13800009006', 1, 0),
    (9007, 'student07', '$2b$10$u73dO/KoMdG.B.vMdGbN2OcBFJeZQ1NuqzTsSelsVwS62BfxFErSq', '学生07', 'student07@example.com', '13800009007', 1, 0),
    (9008, 'student08', '$2b$10$u73dO/KoMdG.B.vMdGbN2OcBFJeZQ1NuqzTsSelsVwS62BfxFErSq', '学生08', 'student08@example.com', '13800009008', 1, 0),
    (9009, 'student09', '$2b$10$u73dO/KoMdG.B.vMdGbN2OcBFJeZQ1NuqzTsSelsVwS62BfxFErSq', '学生09', 'student09@example.com', '13800009009', 1, 0),
    (9010, 'student10', '$2b$10$u73dO/KoMdG.B.vMdGbN2OcBFJeZQ1NuqzTsSelsVwS62BfxFErSq', '学生10', 'student10@example.com', '13800009010', 1, 0)
ON DUPLICATE KEY UPDATE
    username = VALUES(username),
    password_hash = VALUES(password_hash),
    real_name = VALUES(real_name),
    status = 1,
    deleted = 0;

INSERT IGNORE INTO sys_user_role (id, user_id, role_id) VALUES
    (9001, 9001, 1),
    (9002, 9002, 2),
    (9003, 9003, 3),
    (9004, 9004, 3),
    (9005, 9005, 3),
    (9006, 9006, 3),
    (9007, 9007, 3),
    (9008, 9008, 3),
    (9009, 9009, 3),
    (9010, 9010, 3);

INSERT INTO knowledge_base
    (kb_id, kb_name, description, owner_id, status, deleted)
VALUES
    (9001, '软件工程课程知识库', '课程资料、规范与答辩说明', 9002, 1, 0),
    (9002, 'RAG技术资料库', '检索增强生成与向量检索资料', 9002, 1, 0),
    (9003, '数据库设计规范库', 'MySQL 设计与优化规范', 9002, 1, 0),
    (9004, 'SpringBoot实践库', '后端框架与接口规范', 9002, 1, 0),
    (9005, '软件测试资料库', '测试用例与缺陷管理', 9002, 1, 0),
    (9006, '前端开发资料库', 'Vue 与 MVVM 资料', 9002, 1, 0),
    (9007, 'Docker运维资料库', '容器化部署资料', 9002, 1, 0),
    (9008, '项目管理制度库', '项目过程与协作规范', 9002, 1, 0),
    (9009, '安全与权限资料库', 'JWT 与权限控制资料', 9002, 1, 0),
    (9010, '答辩复习资料库', '答辩题卡与复习提纲', 9002, 1, 0)
ON DUPLICATE KEY UPDATE
    kb_name = VALUES(kb_name),
    description = VALUES(description),
    owner_id = 9002,
    status = 1,
    deleted = 0;

INSERT INTO category (category_id, kb_id, parent_id, category_name, sort_order) VALUES
    (9001, 9001, NULL, '课程文档', 1),
    (9002, 9002, NULL, 'RAG基础', 1),
    (9003, 9003, NULL, '事务与索引', 1),
    (9004, 9004, NULL, '接口开发', 1),
    (9005, 9005, NULL, '功能测试', 1),
    (9006, 9006, NULL, 'Vue组件', 1),
    (9007, 9007, NULL, '镜像与容器', 1),
    (9008, 9008, NULL, '过程管理', 1),
    (9009, 9009, NULL, '认证授权', 1),
    (9010, 9010, NULL, '答辩题卡', 1)
ON DUPLICATE KEY UPDATE
    category_name = VALUES(category_name),
    sort_order = VALUES(sort_order);

INSERT INTO tag (tag_id, tag_name) VALUES
    (9001, 'RAG'), (9002, 'Java'), (9003, 'MySQL'), (9004, 'Vue'),
    (9005, 'Docker'), (9006, 'JWT'), (9007, '测试'), (9008, '课程设计'),
    (9009, '权限'), (9010, '答辩')
ON DUPLICATE KEY UPDATE tag_name = VALUES(tag_name);

INSERT INTO document
    (doc_id, kb_id, category_id, uploader_id, title, content, source_type, file_size, chunk_count, status, deleted)
VALUES
    (9100000000000000101, 9001, 9001, 9002, '课程设计要求', '知识库平台需要支持上传、审核发布、检索问答、反馈与拒答转人工。', 2, 1280, 2, 1, 0),
    (9100000000000000102, 9002, 9002, 9002, 'RAG基本原理', 'RAG通过向量检索获取相关资料，再交给大模型生成有依据的回答。', 2, 1560, 2, 1, 0),
    (9100000000000000103, 9003, 9003, 9002, 'MySQL事务设计', '状态变更和日志写入必须放在同一事务中，失败时整体回滚。', 2, 1870, 2, 1, 0),
    (9100000000000000104, 9004, 9004, 9002, 'SpringBoot分层规范', 'Controller负责协议转换，Service承载业务，Mapper负责数据访问。', 2, 1720, 2, 4, 0),
    (9100000000000000105, 9005, 9005, 9002, '接口异常测试', '测试越权、非法状态流转和空文档上传等异常分支。', 2, 1400, 2, 4, 0),
    (9100000000000000106, 9006, 9006, 9002, '前端路由说明', '前端按聊天、上传和文档列表三个业务页面组织。', 2, 980, 2, 0, 0),
    (9100000000000000107, 9007, 9007, 9002, 'Docker镜像构建', '应用镜像通过多阶段构建控制体积，并注入运行环境变量。', 2, 1320, 2, 5, 0),
    (9100000000000000108, 9008, 9008, 9002, '项目协作规范', '所有成员必须保留有效 Git 提交并填写贡献表。', 2, 1100, 2, 3, 0),
    (9100000000000000109, 9009, 9009, 9002, 'JWT权限控制', 'JWT携带用户标识，服务端每次请求校验签名并重新读取角色。', 2, 1600, 2, 1, 0),
    (9100000000000000110, 9010, 9010, 9002, '答辩复习提纲', '重点复习分层、事务、拦截器、状态流转和越权防护。', 2, 1250, 2, 1, 0)
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    content = VALUES(content),
    category_id = VALUES(category_id),
    uploader_id = 9002,
    status = VALUES(status),
    deleted = 0;

INSERT INTO document_chunk
    (chunk_id, doc_id, kb_id, chunk_index, content, token_count, vector_id)
VALUES
    (9200000000000000201, 9100000000000000101, 9001, 0, '主流程：上传文档、审核发布、提问、检索作答、反馈。', 128, '9200000000000000201'),
    (9200000000000000202, 9100000000000000101, 9001, 1, '异常分支：没有检索依据时拒答并生成转人工记录。', 128, '9200000000000000202'),
    (9200000000000000203, 9100000000000000102, 9002, 0, 'RAG先检索再生成，能够降低无依据回答。', 128, '9200000000000000203'),
    (9200000000000000204, 9100000000000000102, 9002, 1, '向量库保存分块索引，关系库保存文档和审计信息。', 128, '9200000000000000204'),
    (9200000000000000205, 9100000000000000103, 9003, 0, '文档和分块写入必须原子完成。', 128, '9200000000000000205'),
    (9200000000000000206, 9100000000000000103, 9003, 1, '事务回滚依赖 undo log，持久化依赖 redo log。', 128, '9200000000000000206'),
    (9200000000000000207, 9100000000000000104, 9004, 0, 'Service层负责审核状态机和权限校验。', 128, '9200000000000000207'),
    (9200000000000000208, 9100000000000000104, 9004, 1, 'Mapper层负责动态分页和多表关联查询。', 128, '9200000000000000208'),
    (9200000000000000209, 9100000000000000105, 9005, 0, '非法状态流转应返回明确的业务错误码。', 128, '9200000000000000209'),
    (9200000000000000210, 9100000000000000105, 9005, 1, '普通用户不能读取其他用户的会话消息。', 128, '9200000000000000210'),
    (9200000000000000211, 9100000000000000106, 9006, 0, 'Vue路由由聊天、上传和文档列表组成。', 128, '9200000000000000211'),
    (9200000000000000212, 9100000000000000106, 9006, 1, '组件通过接口请求后端服务。', 128, '9200000000000000212'),
    (9200000000000000213, 9100000000000000107, 9007, 0, 'Docker使用环境变量注入数据库和JWT配置。', 128, '9200000000000000213'),
    (9200000000000000214, 9100000000000000107, 9007, 1, '容器健康检查调用/api/health。', 128, '9200000000000000214'),
    (9200000000000000215, 9100000000000000108, 9008, 0, '贡献表需要记录模块、类和提交数。', 128, '9200000000000000215'),
    (9200000000000000216, 9100000000000000108, 9008, 1, 'AI使用说明需要如实记录工具和用途。', 128, '9200000000000000216'),
    (9200000000000000217, 9100000000000000109, 9009, 0, 'BCrypt保存密码哈希，JWT保存登录凭证。', 128, '9200000000000000217'),
    (9200000000000000218, 9100000000000000109, 9009, 1, '拦截器校验Token并加载用户角色。', 128, '9200000000000000218'),
    (9200000000000000219, 9100000000000000110, 9010, 0, '状态机需要说明每个状态的处理人。', 128, '9200000000000000219'),
    (9200000000000000220, 9100000000000000110, 9010, 1, '统计指标包括命中率和拒答率。', 128, '9200000000000000220')
ON DUPLICATE KEY UPDATE
    content = VALUES(content),
    token_count = VALUES(token_count);

INSERT IGNORE INTO document_tag (id, doc_id, tag_id) VALUES
    (9001, 9100000000000000101, 9008),
    (9002, 9100000000000000102, 9001),
    (9003, 9100000000000000103, 9003),
    (9004, 9100000000000000104, 9002),
    (9005, 9100000000000000105, 9007),
    (9006, 9100000000000000106, 9004),
    (9007, 9100000000000000107, 9005),
    (9008, 9100000000000000109, 9006),
    (9009, 9100000000000000109, 9009),
    (9010, 9100000000000000110, 9010);

INSERT INTO chat_session
    (session_id, user_id, kb_id, title, status, last_active)
VALUES
    (7300000000000000301, 9003, 9001, '课程要求是什么', 1, NOW()),
    (7300000000000000302, 9004, 9002, 'RAG如何工作', 1, NOW()),
    (7300000000000000303, 9005, 9003, '事务为什么重要', 1, NOW()),
    (7300000000000000304, 9006, 9004, 'Service职责', 1, NOW()),
    (7300000000000000305, 9007, 9005, '异常测试', 1, NOW()),
    (7300000000000000306, 9008, 9006, 'Vue路由', 1, NOW()),
    (7300000000000000307, 9009, 9007, 'Docker部署', 1, NOW()),
    (7300000000000000308, 9010, 9008, 'Git提交要求', 1, NOW()),
    (7300000000000000309, 9003, 9009, 'JWT认证', 1, NOW()),
    (7300000000000000310, 9004, 9010, '答辩重点', 1, NOW())
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    status = 1,
    last_active = VALUES(last_active);

INSERT INTO chat_message
    (message_id, session_id, role, content, token_count, latency_ms, ref_doc_ids, created_at)
WITH RECURSIVE seq(n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 20
)
SELECT 6400000000000000400 + n,
       7300000000000000300 + ((n - 1) DIV 2 + 1),
       IF(MOD(n, 2) = 1, 'user', 'assistant'),
       IF(MOD(n, 2) = 1, CONCAT('演示问题-', n), CONCAT('演示回答-', n)),
       32,
       IF(MOD(n, 2) = 1, NULL, 680),
       IF(MOD(n, 2) = 1, NULL, '9100000000000000101'),
       NOW() - INTERVAL (20 - n) MINUTE
FROM seq
ON DUPLICATE KEY UPDATE content = VALUES(content);

INSERT INTO feedback
    (feedback_id, user_id, message_id, rating, comment)
WITH RECURSIVE seq(n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 10
)
SELECT 9000 + n,
       9003,
       6400000000000000400 + n * 2,
       IF(MOD(n, 3) = 0, 4, 5),
       CONCAT('演示反馈-', n)
FROM seq
ON DUPLICATE KEY UPDATE
    rating = VALUES(rating),
    comment = VALUES(comment);

INSERT INTO favorite (favorite_id, user_id, doc_id) VALUES
    (9001, 9003, 9100000000000000101),
    (9002, 9004, 9100000000000000102),
    (9003, 9005, 9100000000000000103),
    (9004, 9006, 9100000000000000104),
    (9005, 9007, 9100000000000000105),
    (9006, 9008, 9100000000000000106),
    (9007, 9009, 9100000000000000107),
    (9008, 9010, 9100000000000000108),
    (9009, 9003, 9100000000000000109),
    (9010, 9004, 9100000000000000110)
ON DUPLICATE KEY UPDATE created_at = CURRENT_TIMESTAMP(3);

INSERT INTO qa_pair
    (qa_id, kb_id, question, answer, doc_id, hit_count)
VALUES
    (7500000000000000501, 9001, '主流程是什么', '上传、审核发布、提问、检索作答、反馈。', 9100000000000000101, 10),
    (7500000000000000502, 9002, '什么是RAG', '检索增强生成。', 9100000000000000102, 9),
    (7500000000000000503, 9003, '为什么用事务', '保证多表写入原子性。', 9100000000000000103, 8),
    (7500000000000000504, 9004, 'Service做什么', '承载业务规则、权限和事务编排。', 9100000000000000104, 7),
    (7500000000000000505, 9005, '如何测越权', '使用另一用户Token访问目标ID。', 9100000000000000105, 6),
    (7500000000000000506, 9006, '前端有哪些路由', '聊天、上传、文档列表。', 9100000000000000106, 5),
    (7500000000000000507, 9007, '如何做健康检查', '调用/api/health。', 9100000000000000107, 4),
    (7500000000000000508, 9008, '为什么人人要提交', '证明个人贡献和过程真实性。', 9100000000000000108, 3),
    (7500000000000000509, 9009, 'JWT三部分', 'Header、Payload、Signature。', 9100000000000000109, 2),
    (7500000000000000510, 9010, '答辩重点是什么', '结合本组类、接口、SQL和状态机说明。', 9100000000000000110, 1)
ON DUPLICATE KEY UPDATE
    answer = VALUES(answer),
    hit_count = VALUES(hit_count);

INSERT INTO operation_log
    (log_id, user_id, operation, target_type, target_id, detail, ip, created_at)
WITH RECURSIVE seq(n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 10
)
SELECT 8500000000000000600 + n,
       9003,
       ELT(1 + MOD(n, 5), 'LOGIN', 'ASK', 'ANSWERED', 'REFUSAL', 'TRANSFER_MANUAL'),
       'session',
       CAST(7300000000000000301 AS CHAR),
       JSON_OBJECT('seed', n),
       '127.0.0.1',
       NOW() - INTERVAL n MINUTE
FROM seq
ON DUPLICATE KEY UPDATE detail = VALUES(detail);

SELECT 'sys_user' AS table_name, COUNT(*) AS seed_rows
FROM sys_user WHERE user_id BETWEEN 9001 AND 9010
UNION ALL
SELECT 'knowledge_base', COUNT(*) FROM knowledge_base WHERE kb_id BETWEEN 9001 AND 9010
UNION ALL
SELECT 'document', COUNT(*) FROM document WHERE doc_id BETWEEN 9100000000000000101 AND 9100000000000000110
UNION ALL
SELECT 'chat_session', COUNT(*) FROM chat_session WHERE session_id BETWEEN 7300000000000000301 AND 7300000000000000310
UNION ALL
SELECT 'chat_message', COUNT(*) FROM chat_message WHERE message_id BETWEEN 6400000000000000401 AND 6400000000000000420;
