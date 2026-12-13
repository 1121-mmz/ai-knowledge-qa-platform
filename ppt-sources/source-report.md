# source-report

![source-report_p1_0.jpeg](source-report_files/source-report_p1_0.jpeg)

# 课程设计报告

### AI 智能知识库问答平台

课程名称：

Java Web 后端开发技术学    院：

示范性软件工程学院授课教师：

丁玺润专业班级：

软工2402 项目经理：

张萌萌项目成员：

王瀚、张萌萌、谭朝源

<!-- Page 2 -->

项目成员：

王瀚（甲）：Java 后端与 RAG 对接张萌萌（乙）：数据库设计与调优，项目经理谭朝源（丙）：数据库数据与运维 2026 年12 月

<!-- Page 3 -->

AI 智能知识库问答平台摘  要本项目面向课程知识资料分散、检索效率低和生成式模型容易无依据作答的问题，设计并实现 AI 智能知识库问答平台。系统选题对应 T57，采用 Vue 3 前端、Spring Boot 3 后端、MySQL 8 数据库和 FastAPI RAG 服务的前后端分离架构。平台支持三类角色、文档上传与解析、审核发布、会话问答、回答引用、用户反馈、操作日志、命中率与拒答率统计。文档主流程包含草稿、处理中、待审核、已发布、已归档五个状态，并设置处理失败与审核驳回异常分支；所有状态变更由后端状态机校验并写入操作日志。RAG 服务只在文档审核通过后建立向量索引，提问时按知识库检索 Top-3 分块，返回引用列表；没有可支撑依据时拒答并生成转人工记录。数据库采用 15 表、4 个业务域设计，并结合主键分层、索引优化、事务和百万级数据生成材料，支撑课程项目对数据库设计和运维的考核。

后端使用 JWT 认证、BCrypt 密码哈希、拦截器角色校验和资源所有权检查，覆盖管理员、知识库管理员、普通用户三类权限，防止水平越权。工程按 Controller、Service、Mapper 分层，使用 Entity、DTO、VO 和统一 Result 响应。文档上传、分块写入和状态变更采用事务；查询部分包含多表关联、动态条件分页与聚合统计。截至报告生成时，Java 21 编译、6 个单元测试、Spring Boot 启动、OpenAPI 文档、未登录拦截、MySQL 隔离库全链路和真实 RAG 问答均已验证；真实回答能够返回引用，无依据问题能够拒答并生成转人工记录。

关键词：知识库问答；Spring Boot；MySQL；RAG；JWT；文档状态机

I

<!-- Page 4 -->

**AI-Powered Knowledge Base Question Answering Platform** **Abstract** This project addresses the fragmentation of course knowledge materials, inefficient information retrieval, and the tendency of large language models to answer without evidence. The system follows topic T57 and adopts a separated architecture consisting of a Vue 3 frontend, a Spring Boot 3 backend, MySQL 8, and a FastAPI RAG service. It provides three role types, document upload and parsing, review and publishing, session-based question answering, citations, feedback, audit logs, and statistics for hit and refusal rates.

The document workflow contains five normal states and explicit failure and rejection branches. Every transition is validated by a backend state machine and recorded with the operator, time, source state, target state, and remark. A document is indexed by the RAG service only after approval. During question answering, the service retrieves the top three chunks within the selected knowledge base, returns citations, and produces a manual- transfer record when no supporting evidence is available. The backend uses JWT, BCrypt, interceptor-based role checks, and ownership checks to reduce privilege-escalation and horizontal-access risks. Java 21 compilation, unit tests, application startup, OpenAPI exposure, unauthenticated request rejection, full MySQL integration, and real RAG answering have been verified. The real RAG answer returns citations, while an unsupported question is refused and recorded for manual transfer.

**Keywords:**Knowledge Base QA; Spring Boot; MySQL; RAG; JWT; Document Workflow

II

<!-- Page 5 -->

## 目  录

1 引言............................................................................................1 1.1 项目背景与意义............................................................................1 1.2 项目目标与范围............................................................................1 1.3 开发环境与团队分工........................................................................2 2 相关技术........................................................................................2 2.1 Vue 3 与 MVVM.............................................................................2 2.2 Spring Boot 3 与 MyBatis-Plus.............................................................3 2.3 MySQL 8 与事务机制........................................................................3 2.4 JWT、BCrypt 与拦截器......................................................................3 2.5 RAG 与向量检索............................................................................3 3 需求分析........................................................................................4 3.1 角色与权限需求............................................................................4 3.2 功能需求..................................................................................4 3.3 文档状态与异常分支........................................................................4 3.4 非功能需求................................................................................5 4 系统总体设计...................................................................................5 4.1 系统总体架构..............................................................................5 4.2 模块划分..................................................................................6 4.3 核心业务流程..............................................................................7 4.4 接口设计..................................................................................7 5 数据库设计......................................................................................8 5.1 数据模型与表结构..........................................................................8 5.2 索引与查询优化............................................................................9 5.3 事务与一致性..............................................................................9 5.4 数据生成与运维............................................................................9 6 系统实现.......................................................................................10 6.1 后端工程结构.............................................................................10 6.2 认证与权限...............................................................................10 6.3 文档上传与审核...........................................................................10 6.4 RAG 问答与拒答...........................................................................11 6.5 反馈、日志与统计.........................................................................11 6.6 前端与后端衔接...........................................................................11 7 测试与结果.....................................................................................12 7.1 单元测试与构建...........................................................................12 7.2 接口冒烟测试.............................................................................13 7.3 功能测试设计.............................................................................13 7.4 全链路联调结果...........................................................................13

8 总结与展望.....................................................................................14

参考文献.........................................................................................15

III

<!-- Page 6 -->

1 引言随着课程资料、项目规范、技术文档和答辩材料不断累积，传统按目录浏览或关键词全文搜索的方式难以快速定位与问题直接相关的内容。生成式大模型可以改善自然语言交互体验，但若只依赖模型参数知识，容易出现事实遗漏、答非所问或编造依据的问题。检索增强生成（Retrieval- Augmented Generation，RAG）将外部知识检索与大模型生成结合，为知识库问答提供了可追溯、可更新的实现路径。

本项目选择 T57“AI 智能知识库问答平台”，目标是把文档管理、审核发布、向量检索、有依据回答、用户反馈和统计分析连成一条可演示的完整业务链。系统不是单纯聊天页面，而是带有角色权限、文档状态、日志、事务和统计指标的后台业务系统。

1.1 项目背景与意义软件工程课程项目同时承载 JavaWeb、数据库和 MVVM 前端三门课程的实践要求。项目需要满足三角色、至少六张业务表、五个状态、异常分支、统计指标、三层后端结构、JWT 权限、多条件查询和事务等约束。知识库问答平台天然涉及结构化数据、非结构化文档和生成式模型，能够把数据库设计、后端业务、前端交互与 RAG 技术放在同一业务场景中，而不是拼接互不相关的功能。

从用户价值看，普通用户可以围绕指定知识库提问并查看引用；知识库管理员负责文档上传、解析、审核、发布与归档；系统管理员负责用户、角色、全局统计和审计。从教学价值看，项目可以展示状态机、事务、权限、查询优化、百万级数据和向量检索之间的联系，便于答辩时说明设计取舍。

1.2 项目目标与范围项目完成后应能观察到以下结果：

- 三类角色登录后看到不同菜单与可执行操作，越权请求被后端拒绝。
- 管理员上传文档后，文档经历处理、待审核、发布或驳回，状态日志可查询。
- 只有已发布文档进入 RAG；普通用户看不到未发布文档。
- 用户提问后得到回答及引用；没有依据时返回拒答并生成转人工记录。
- 反馈、操作日志、命中率、拒答率和文档状态分布可统计。
- 项目能够以 Maven 构建为可执行 JAR，并具备健康检查和接口文档。

范围边界包括：项目只使用课程范围内的前后端、MySQL、JWT、RAG 和容器化基础能力，不引入

微服务、消息队列、支付或短信等额外业务；模型与向量服务采用本地部署；数据均为模拟数据，不

第1页

<!-- Page 7 -->

使用真实个人信息、密码或密钥。

1.3 开发环境与团队分工表 1-1 开发环境

|项目|配置或说明|
|---|---|
|操作系统|Windows 11|
|Java|JDK 21|
|后端|Spring Boot 3.3.5、MyBatis-Plus 3.5.9、Maven|
|数据库|MySQL 8.0.27、InnoDB、utf8mb4|
|前端|Vue 3、Vite、Vue Router|
|RAG|FastAPI、ChromaDB、Ollama、qwen:4b、nomic-<br>embed-text|
|文档与接口|Knife4j、OpenAPI 3、Apache PDFBox|

表 1-2 团队分工

|角色|主要职责|本报告对应内容|
|---|---|---|
|甲|Spring Boot 业务、中间件、JWT<br>权限、文档状态机、RAG 对接|后端与系统集成|
|乙|15 表设计、索引与 EXPLAIN、事<br>务、并发、ER 图|数据库设计与调优|
|丙|百万数据、存储过程与触发器、<br>binlog、主从复制|数据与运维|

2 相关技术 2.1 Vue 3 与 MVVM 前端采用 Vue 3 组合式 API，页面状态由响应式数据驱动，视图根据状态自动更新，符合 MVVM

中数据与视图分离的思想。现有工程包含聊天、上传和文档列表三个路由。聊天页面维护会话列表、

消息列表、选中状态和流式回答状态；上传页面负责选择文件和展示结果；文档列表页面负责查询与

第2页

<!-- Page 8 -->

清空知识库。前后端分离后，前端通过 HTTP 和JWT 与 Spring Boot 交互，展示数据以数据库和 RAG 返回结果为准。

2.2 Spring Boot 3 与 MyBatis-Plus Spring Boot 通过起步依赖简化 Web、参数校验、JSON 序列化和内嵌 Tomcat 配置。后端按 Controller、Service、Mapper 分层：Controller 负责协议转换和参数校验，Service 承载权限、状态机、事务和业务规则，Mapper 负责 SQL 与数据映射。MyBatis-Plus 提供通用 CRUD 和分页能力，复杂多表查询使用 XML 动态 SQL，既减少重复代码，又能保留对索引和执行计划的可控性。

2.3 MySQL 8 与事务机制 MySQL 8 使用 InnoDB 存储引擎，支持事务、行级锁、MVCC 和外键。系统使用 15 张表覆盖用户角色、知识库、问答和辅助域；小表使用自增 BIGINT，流水型大表使用雪花 ID。文档、分块、会话、消息和日志等写操作通过事务保证原子性；索引设计围绕按会话拉取消息、按用户查询会话、关键词搜索文档和按时间统计等高频查询展开。

2.4 JWT、BCrypt 与拦截器用户密码使用 BCrypt 加盐哈希存储，数据库中不保存明文。登录成功后由后端签发 JWT，客户端在 Authorization 请求头中携带 Bearer Token。JWT 拦截器校验签名和有效期，重新读取用户状态与角色；角色拦截器读取接口上的权限注解，拒绝无权限调用。业务层还会校验会话、文档、知识库归属，防止仅修改 URL 中的资源 ID 就访问他人数据。

2.5 RAG 与向量检索 RAG 的核心是先从外部知识库检索相关资料，再将资料作为上下文交给大模型生成回答。本项目使用 Ollama 的 qwen:4b 作为对话模型，nomic-embed-text 生成向量，ChromaDB 保存分块向量。

FastAPI 服务对文档进行解析、分块和入库；Java 后端只在文档审核通过后触发入库，并在提问时把知识库 ID、问题和最近对话历史发送给 RAG 服务。

第3页

<!-- Page 9 -->

3 需求分析 3.1 角色与权限需求表 3-1 角色权限

|角色|核心权限|典型禁止操作|
|---|---|---|
|ADMIN|用户与角色管理、所有知识库与<br>文档、全局统计、审计日志|不能绕过审核直接修改状态|
|KB ADMIN<br>_|维护本人知识库、分类、文档上<br>传、审核、发布、归档|不能访问他人会话，不能管理全<br>局用户|
|USER|查看已发布文档、创建会话、提<br>问、反馈|不能查看未发布文档或他人会话|

3.2 功能需求表 3-2 功能需求

|模块|需求|验收观察点|
|---|---|---|
|认证|注册、登录、当前用户|密码不可明文；Token 过期返回<br>401|
|文档|上传、解析、分块、查询、审<br>核、归档|非法状态流转返回 409 业务码|
|问答|创建会话、提问、引用、拒答|回答可追溯；无依据生成转人工<br>记录|
|反馈|对回答评分和评论|只能评价自己会话中的消息|
|统计|文档状态、提问量、命中率、拒<br>答率|管理员可按时间查看聚合结果|
|审计|关键操作写入日志|记录处理人、时间、目标和备注|

3.3 文档状态与异常分支

文档主流程为草稿、处理中、待审核、已发布、已归档五个状态。上传后系统先解析并写入分块，

第4页

<!-- Page 10 -->

随后进入待审核；知识库管理员可通过或驳回。解析或索引异常时进入失败状态，上传人可重试。审核驳回回到草稿。每次流转必须通过状态机，数据库只接受合法目标状态。

![source-report_p10_1.jpeg](source-report_files/source-report_p10_1.jpeg)

图 3-1 文档主流程与异常分支 3.4 非功能需求

- 安全性：BCrypt、JWT、角色校验、资源所有权校验、错误信息不泄露敏感配置。
- 一致性：文档与分块写入使用事务，状态与日志同事务提交。
- 可维护性：三层结构、DTO/VO、统一响应与异常处理、配置环境变量外置。
- 性能：核心查询使用索引；分页限制最大条数；RAG 只检索 Top-3 分块。
- 可观测性：健康检查、操作日志、文档状态统计、命中率与拒答率。

4 系统总体设计 4.1 系统总体架构系统由浏览器前端、Spring Boot 业务后端、MySQL 关系库、FastAPI RAG 服务、ChromaDB 向量库和 Ollama 模型组成。前端仅访问 Spring Boot；Spring Boot 负责认证、权限、状态机、事务、数据持久化和审计，并在审核发布或提问时调用 RAG 服务。这种结构避免前端直接信任向量服务，也让 JWT 与数据库权限统一落在业务后端。

第5页

<!-- Page 11 -->

![source-report_p11_2.jpeg](source-report_files/source-report_p11_2.jpeg)

图 4-1 系统总体架构 4.2 模块划分表 4-1 后端模块划分

|模块|关键类/文件|职责|
|---|---|---|
|认证权限|JwtService、<br>JwtAuthInterceptor、<br>RoleInterceptor|登录签发、Token 校验、角色控<br>制|
|文档|DocumentService、<br>DocumentStateMachine、TextChunker|上传解析、状态流转、分块|
|问答|ChatService、RagClient|会话校验、RAG 调用、消息与引<br>用落库|
|知识库|KnowledgeBaseService、<br>CategoryService、TagService|基础数据维护与归属检查|
|反馈统计|FeedbackService、StatsService|评价、聚合指标和趋势|
|审计|OperationLogService|状态变更、拒答、转人工和运维<br>日志|

第6页

<!-- Page 12 -->

4.3 核心业务流程知识入库阶段：KB_ADMIN 上传文件，后端校验文件类型和知识库归属，保存原始文件，解析 PDF/TXT/MD，按 800 字符、100 字符重叠分块，写入 document 与 document_chunk，记录状态和日志，提交审核。审核通过后，后端把原始文件、doc_id、kb_id 和标题传给RAG；RAG 分块向量化并写入 ChromaDB，失败则返回明确错误。

问答阶段：USER 创建绑定知识库的会话，后端校验会话所有权，保存用户问题并写 ASK 日志，调用 RAG。RAG 在指定 kb_id 内检索 Top-3 分块，存在依据时生成回答并返回引用；无依据时返回拒答标记。后端保存助手消息、引用文档 ID 、延迟时间，并写 ANSWERED 、REFUSAL 或 TRANSFER_MANUAL 日志。

![source-report_p12_3.jpeg](source-report_files/source-report_p12_3.jpeg)

图 4-2 RAG 入库、问答与拒答流程 4.4 接口设计接口采用 REST 风格，统一前缀为 /api，统一返回 Result，包含 code、message、data 和 timestamp。登录、注册和健康检查为白名单；其余接口经 JWT 拦截器后进入角色和业务校验。当前控制器共提供 40 个接口，覆盖认证、用户、知识库、分类、标签、文档、会话、问答、反馈、统计和运维查询。

第7页

<!-- Page 13 -->

表 4-2 接口模块概览

|模块|主要接口|数量|
|---|---|---|
|认证/用户|/api/auth/*、/api/users/*、/<br>api/roles|8|
|知识库基础数据|/api/kbs/*、/api/<br>categories/*、/api/tags/*|11|
|文档|/api/documents、upload、<br>review、archive、retry|9|
|会话与问答|/api/sessions/*、/api/chat/<br>ask|6|
|反馈/统计/运维|/api/feedback、/api/<br>stats/*、/api/ops/logs|5|
|健康检查|/api/health|1|

5 数据库设计 5.1 数据模型与表结构数据库名称为 ai_kb_qa，共 15 张表，按四个域组织。用户角色域包含 sys_user、sys_role、 sys_user_role；知识库域包含 knowledge_base、category、tag、document、document_chunk、 document_tag；问答域包含 chat_session、chat_message、qa_pair；辅助域包含 favorite、 feedback、operation_log。小表使用自增 BIGINT，文档、分块、会话、消息、日志和问答对使用应用层雪花 ID。

表 5-1 数据域与主要表

|数据域|表|作用|
|---|---|---|
|用户角色|sys user / sys role /<br>_ _<br>sys user role<br>_ _|账号、角色、授权关系|
|知识库|knowledge base / category /<br>_<br>tag|知识库、分类和标签|
|知识库|document / document chunk /<br>_<br>document tag<br>_|文档、分块和标签关联|

第8页

<!-- Page 14 -->

|数据域|表|作用|
|---|---|---|
|问答|chat session / chat message /<br>_ _<br>qa pair<br>_|会话、消息和标准问答对|
|辅助|favorite / feedback /<br>operation log<br>_|收藏、反馈和操作日志|

外键采用分层策略：用户角色关联、文档标签、收藏和反馈等小表使用物理外键和级联；消息、日志、分块等大表使用逻辑外键，避免批量导入时逐行校验和跨库无法建外键的问题。文档表通过 chunk_count、document_chunk 通过 kb_id、chat_message 通过 ref_doc_ids 进行有限反范式，以减少 COUNT、JOIN 和引用查询成本。

5.2 索引与查询优化乙的数据库交付包含优化前/后 EXPLAIN 对比。高频查询及对应索引如下：按会话拉消息使用 (session_id, created_at DESC)；按用户查会话使用 (user_id, status, updated_at DESC)；文档关键词检索使用 ngram 全文索引；按时间统计使用 created_at 索引。Java 后端新增 idx_doc_workflow(kb_id, status, deleted, created_at)，服务文档审核列表和状态统计。

深分页演示使用雪花 ID 作为游标，例如 WHERE message_id < :lastId ORDER BY message_id DESC LIMIT 10，避免 LIMIT 1000000,10 扫描大量无用行。多条件文档分页使用 XML 动态 SQL，仅按传入参数追加 kb_id、category_id、status、uploader_id、keyword 和时间范围条件。

5.3 事务与一致性上传文档时，document 与 document_chunk 的写入必须原子完成；删除会话时需要先获取消息 ID 清理反馈，再删除消息和会话；问答落库时需要同时写消息、更新会话活跃时间和操作日志。以上操作均使用事务。外部 RAG 调用不放在长时间数据库事务中，先完成外部调用，再提交状态和日志，减少长事务和锁持有时间。

5.4 数据生成与运维丙的交付使用 SQL 递归 CTE 和 Java 多线程 JDBC 两种方式生成约 123 万条数据，其中

chat_message 单表 100 万条，operation_log 20 万条。另提供删除文档触发器、热度重算存储过程

binlog 按时间点恢复和主从复制文档。Java 后端通过索引、分页和游标查询与这些数据结构衔接，

第9页

<!-- Page 15 -->

避免直接加载百万级消息到内存。

6 系统实现 6.1 后端工程结构后端根包为 com.dingxirun.kbqa，包含 common、config、controller、document、dto、 entity、integration.rag、mapper、security、service 和 vo。全局异常处理将参数校验、业务异常、重复键和系统异常转换为统一响应；错误码区分 400、401、403、404、409、422、502 和 500，便于前端和测试集合判断。

Controller  →  Service  →  Mapper  →  MySQL │            │ │            ├─ 状态机与事务 │            ├─ 资源归属校验 │            └─ RAG 客户端 └─ 参数校验、统一Result 6.2 认证与权限注册时校验用户名唯一性，BCrypt 生成密码哈希并分配 USER 角色。登录校验账号状态和密码后签发 JWT，claims 中包含用户 ID、用户名和角色。JwtAuthInterceptor 每次请求重新查询用户状态和角色，避免停用账号或角色变更后旧 Token 继续生效。

角色拦截器读取 @RequireRole 注解，仅 ADMIN 可访问用户和运维接口；ADMIN 或 KB_ADMIN 可管理知识库和文档；普通用户只能访问已发布文档、自己的会话和反馈。会话服务在每次按 ID 读取或删除时校验 session.user_id，有效防止水平越权。

6.3 文档上传与审核 DocumentService 接收 MultipartFile，限制 PDF/TXT/MD 和 20MB。文件保存到独立目录， PDFBox 提取正文，TextChunker 进行 800/100 分块。文档和分块在同一事务内写入， DocumentStateMachine 只允许合法状态转换。审核通过时 RagClient 上传原始文件并返回分块数；

归档和删除时调用 RAG 文档级删除接口。

case DRAFT          -> EnumSet.of(PROCESSING, PENDING_REVIEW)

case PROCESSING     -> EnumSet.of(PENDING_REVIEW, DRAFT, FAILED)

case PENDING_REVIEW -> EnumSet.of(PUBLISHED, DRAFT, FAILED)

第10页

<!-- Page 16 -->

case PUBLISHED      -> EnumSet.of(ARCHIVED) case FAILED         -> EnumSet.of(PENDING_REVIEW) 6.4 RAG 问答与拒答 RAG 改造版增加 POST /chat/ask。Java 后端将会话 ID、知识库 ID、问题和最近历史传给RAG；

RAG 按 kb_id 过滤后检索 Top-3 分块，构造只允许依据知识库回答的提示词。若结果为空或模型明确表示资料不足，则返回 grounded=false、空引用和固定拒答文案。Java 后端收到拒答后写 REFUSAL 和 TRANSFER_MANUAL 日志，并把日志 ID 作为人工工单号。

{ "answer": "知识库中暂未找到可支撑回答的内容，建议转人工处理。", "grounded": false, "citations": [], "latencyMs": 386, "manualTicketId": 9500000000000000611 } 6.5 反馈、日志与统计反馈接口校验目标消息属于当前用户会话，评分限制为 1 至 5，重复反馈返回 409。

OperationLogService 统一记录 LOGIN、UPLOAD_DOC、SUBMIT_REVIEW、PUBLISH_DOC、REJECT_DOC、 ASK、REFUSAL、TRANSFER_MANUAL 等操作。StatsService 通过聚合查询返回用户数、知识库数、文档数、待审核数、会话数、消息数、今日提问、今日拒答、命中率和拒答率，并提供每日趋势与文档状态分布。

6.6 前端与后端衔接前端已重构为深色知识工作台，使用统一 API 客户端连接 Spring Boot 8080，并把 JWT 保存在本地会话中。登录页提供三类演示账号，工作台展示检索入口、发布链路和关键指标；聊天页支持历史会话、消息流、复制回答、反馈、引用卡片和拒答转人工提示；文档库提供筛选、分页、正文与分块详情；上传页完成拖放、元数据、标签和提交审核；审核中心支持通过或驳回；统计和用户管理按角色显示。移动端使用抽屉导航和表单优先布局。

第11页

<!-- Page 17 -->

![source-report_p17_4.jpeg](source-report_files/source-report_p17_4.jpeg)

图 6-1 重构后的知识工作台（桌面与移动端） 7 测试与结果 7.1 单元测试与构建后端使用 JDK 21 和 Maven 完成编译打包。单元测试覆盖文档状态机、非法状态拒绝、失败重试空文本、短文和长文重叠分块。测试命令为 mvn test，结果为 6 个测试全部通过。mvn package 生成的 Spring Boot 可执行 JAR 位于 backend/target。

表 7-1 构建与单元测试

|检查项|命令/方式|结果|
|---|---|---|
|编译打包|mvn -DskipTests package|BUILD SUCCESS|
|单元测试|mvn test|6 tests, 0 failures, 0 errors|
|Java 版本|java -version|Java 21.0.13|
|全链路验收|verify a.ps1 -RagEnabled<br>_<br>-Force|VERIFY A PASS<br>_ _|
|真实 RAG|qwen:4b + ChromaDB|grounded=true，引用非空|
|前端构建|npm run build|Vite build 成功|

第12页

<!-- Page 18 -->

7.2 接口冒烟测试使用故意无效的数据库配置启动应用，验证 Spring 上下文、Tomcat、拦截器和 OpenAPI 均可初始化。健康检查返回 HTTP 200，OpenAPI 文档返回 HTTP 200，未携带 Token 访问 /api/auth/me 返回 HTTP 401。前端另在 1440、1024、768、390 和 320 宽度下检查登录、工作台、问答、文档库、上传、审核、统计和用户管理，页面级错误为 0，并实际完成会话提问、拒答转人工、上传文档和审核发布。

7.3 功能测试设计表 7-2 功能与异常测试

|场景|输入/操作|预期结果|
|---|---|---|
|主流程|KB ADMIN 上传并审核，USER 提<br>_<br>问|回答返回引用，消息和日志落库|
|非法状态|直接审核草稿文档|返回 409，状态不变|
|越权|USER 调用 /api/users 或读他人<br>会话|返回 403|
|无依据|提问知识库不存在的内容|grounded=false，生成转人工记<br>录|
|重复反馈|同一用户重复评价同一消息|返回 409|
|Token 过期|使用无效或过期 Token|返回 401|

7.4 全链路联调结果在 MySQL 8.0.27 的隔离库 ai_kb_qa_verify 上执行 schema、索引、状态补丁和种子数据，随后启动 Spring Boot、Ollama、nomic-embed-text、qwen:4b 与 ChromaDB 完成全链路验收。三角色登录、403 越权拒绝、会话创建、无依据拒答、转人工、反馈、统计、文档上传、提交审核和审核发布全部通过，验收脚本最终输出 VERIFY_A_PASS。

真实 RAG 问答提出问题“自动验收入库文档中，知识库主流程包括哪些步骤？”，模型回答“知

识库验收文档中，知识库主流程包括上传、审核发布、提问、回答和反馈。”，接口返回

grounded=true、非空引用文档 ID，实测延迟 394ms。无依据问题返回“知识库中暂未找到可支撑回

答的内容”，同时生成 REFUSAL 与 TRANSFER_MANUAL 日志。

第13页

<!-- Page 19 -->

![source-report_p19_5.jpeg](source-report_files/source-report_p19_5.jpeg)

图 7-1 Knife4j 接口文档与接口统计 8 总结与展望本项目围绕 AI 知识库问答场景，完成了从数据库、后端、前端到 RAG 服务的整体设计。甲的后端部分重点解决了 JWT 认证、三角色权限、文档状态机、上传分块、审核发布、RAG 对接、拒答转人工、反馈统计和统一异常处理。系统设计把“只基于已发布文档回答”作为核心约束，通过审核后再索引、文档级向量删除、引用返回和无依据拒答形成完整闭环。

项目的工程价值不只在于聊天界面，而在于状态、权限、事务与数据一致性。文档不经过审核不能进入问答；普通用户无法通过修改 ID 越权；状态流转和日志必须同时提交；RAG 不可用时后端能够明确失败，而不是返回伪成功。上述规则使系统具备可演示、可审计和可解释的特点。

后续工作包括：进一步评估向量召回阈值和引用质量；为上传、问答和反馈增加更细粒度的限流；

完善Docker 多阶段构建与 compose 编排；按评分表录制答辩视频并整理个人贡献、AI 使用说明和 Git 提交证据。

- 部署：将 Spring Boot、MySQL、FastAPI、Ollama 和 ChromaDB 编排为一键启动的 Compose

环境。

- 质量评估：建立问题、标准答案和引用文档评测集，量化命中率与拒答率。
- 演示：按登录、上传审核、RAG 问答、拒答转人工和统计的顺序录制 2 分钟视频。
- 提交：补齐贡献表、学号、Git 提交数和 tag，冻结答辩版本。

第14页

<!-- Page 20 -->

参考文献 [1] Spring Boot Reference Documentation, version 3.3.x, 2024.

[2] MyBatis-Plus Documentation, 3.5.x, https://baomidou.com/.

[3] Oracle. MySQL 8.0 Reference Manual, 2024.

[4] JJWT Documentation, 0.12.x, https://github.com/jwtk/jjwt.

[5] Lewis P, Perez E, Piktus A, et al. Retrieval-Augmented Generation for Knowledge-Intensive NLP Tasks. NeurIPS, [6] Vue.js Documentation, https://vuejs.org/.

[7] OWASP. JSON Web Token for Java Cheat Sheet.

[8] Chroma Documentation, https://docs.trychroma.com/.

[9] 2026-2027-1期末综合项目共用选题库与JavaWeb期末考查方案（内部课程资料）.

第15页
