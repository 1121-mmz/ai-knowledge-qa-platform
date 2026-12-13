# AI 智能知识库问答平台 —— ER 图

> 15 张表 / 4 个域：用户角色域、知识库域、问答域、辅助域。
> 本文件是 Mermaid 源码，GitHub / Typora / VS Code(Mermaid 插件) 可直接渲染成图。

## 实体关系总图

```mermaid
erDiagram
    SYS_USER ||--o{ SYS_USER_ROLE : "拥有角色"
    SYS_ROLE ||--o{ SYS_USER_ROLE : "被授予"
    SYS_USER ||--o{ KNOWLEDGE_BASE : "拥有(owner)"
    KNOWLEDGE_BASE ||--o{ CATEGORY : "包含分类"
    CATEGORY ||--o{ CATEGORY : "父子分类"
    KNOWLEDGE_BASE ||--o{ DOCUMENT : "包含文档"
    CATEGORY ||--o{ DOCUMENT : "归类"
    DOCUMENT ||--|{ DOCUMENT_CHUNK : "切分为"
    DOCUMENT ||--o{ DOCUMENT_TAG : "打标签"
    TAG ||--o{ DOCUMENT_TAG : "标签归属"
    SYS_USER ||--o{ FAVORITE : "收藏"
    DOCUMENT ||--o{ FAVORITE : "被收藏"
    SYS_USER ||--o{ FEEDBACK : "反馈"
    CHAT_MESSAGE ||--o{ FEEDBACK : "被评价"
    SYS_USER ||--o{ CHAT_SESSION : "发起会话"
    KNOWLEDGE_BASE ||--o{ CHAT_SESSION : "会话关联库"
    CHAT_SESSION ||--|{ CHAT_MESSAGE : "包含消息"
    KNOWLEDGE_BASE ||--o{ QA_PAIR : "沉淀问答对"
    DOCUMENT ||--o{ QA_PAIR : "问答来源"
    SYS_USER ||--o{ OPERATION_LOG : "操作记录"

    SYS_USER {
        BIGINT user_id PK "自增"
        VARCHAR username UK
        VARCHAR password_hash
        TINYINT status
    }
    SYS_ROLE {
        BIGINT role_id PK "自增"
        VARCHAR role_code UK "ADMIN/KB_ADMIN/USER"
    }
    SYS_USER_ROLE {
        BIGINT id PK "自增"
        BIGINT user_id FK
        BIGINT role_id FK
    }
    KNOWLEDGE_BASE {
        BIGINT kb_id PK "自增"
        VARCHAR kb_name UK
        BIGINT owner_id FK
    }
    CATEGORY {
        BIGINT category_id PK "自增"
        BIGINT kb_id FK
        BIGINT parent_id FK "自引用"
    }
    TAG {
        BIGINT tag_id PK "自增"
        VARCHAR tag_name UK
    }
    DOCUMENT {
        BIGINT doc_id PK "雪花ID"
        BIGINT kb_id "逻辑外键"
        BIGINT category_id "逻辑外键"
        BIGINT uploader_id "逻辑外键"
        VARCHAR title
        INT chunk_count "冗余计数"
    }
    DOCUMENT_CHUNK {
        BIGINT chunk_id PK "雪花ID"
        BIGINT doc_id "逻辑外键"
        VARCHAR vector_id "向量库ID"
        INT chunk_index
    }
    DOCUMENT_TAG {
        BIGINT id PK "自增"
        BIGINT doc_id FK
        BIGINT tag_id FK
    }
    CHAT_SESSION {
        BIGINT session_id PK "雪花ID"
        BIGINT user_id "逻辑外键"
        BIGINT kb_id "逻辑外键"
        DATETIME last_active
    }
    CHAT_MESSAGE {
        BIGINT message_id PK "雪花ID"
        BIGINT session_id "逻辑外键"
        VARCHAR role "user/assistant/system"
        TEXT content
    }
    QA_PAIR {
        BIGINT qa_id PK "雪花ID"
        BIGINT kb_id "逻辑外键"
        VARCHAR question
        TEXT answer
        BIGINT hit_count "热度"
    }
    FAVORITE {
        BIGINT favorite_id PK "自增"
        BIGINT user_id FK
        BIGINT doc_id FK
    }
    FEEDBACK {
        BIGINT feedback_id PK "自增"
        BIGINT user_id FK
        BIGINT message_id "逻辑外键"
        TINYINT rating "1~5"
    }
    OPERATION_LOG {
        BIGINT log_id PK "雪花ID"
        BIGINT user_id "逻辑外键"
        VARCHAR operation
        DATETIME created_at
    }
```

## 关系与基数说明

| 关系 | 基数 | 外键类型 | 级联策略 | 说明 |
|------|------|---------|---------|------|
| 用户 ↔ 角色 | 多对多 | 物理外键 | 用户删→授权级联删 | 通过 sys_user_role 中间表 |
| 用户 → 知识库 | 一对多 | 物理外键 | RESTRICT | 有知识库的管理员不可直接删 |
| 知识库 → 分类 | 一对多 | 物理外键 | CASCADE | 自引用 parent_id 用 SET NULL |
| 知识库 → 文档 | 一对多 | **逻辑外键** | 应用层+事务保证 | 大表避免级联大事务 |
| 文档 → 分块 | 一对多 | **逻辑外键** | 事务内显式删除 | 分块量千万级 |
| 文档 ↔ 标签 | 多对多 | 物理外键 | CASCADE | 中间表 document_tag |
| 会话 → 消息 | 一对多 | **逻辑外键** | 事务内显式删除 | 消息百万级 |
| 用户 → 收藏/反馈 | 一对多 | 物理外键 | CASCADE | 小表 |
| 用户 → 操作日志 | 一对多 | **逻辑外键** | 无 | 日志只追加 |

## 三域业务闭环（答辩讲"业务闭环"用）

1. **知识入库闭环**：KB_ADMIN 建知识库 → 建分类 → 上传文档（事务：文档+分块+标签原子写入）→ 分块对接向量库。
2. **问答闭环**：USER 发起会话 → 提问（RAG 检索分块）→ AI 回答落库（事务：消息+活跃时间+日志+热度）→ 用户反馈/收藏。
3. **运营闭环**：沉淀优质问答对(qa_pair) → 热度统计 → 操作日志分析 → binlog 恢复 / 主从读写分离（丙负责）。

## 设计亮点（答辩可主动讲）

- **反范式冗余**：document.chunk_count 避免每次 COUNT；document_chunk.kb_id 冗余支持按库过滤；chat_message.ref_doc_ids 冗余引用文档。
- **软删除 + 物理删除混合**：文档/知识库/会话用 deleted/status 软删除保留数据；消息用物理删除避免大表膨胀。
- **雪花 ID 与向量库对齐**：document_chunk.chunk_id 与向量主键映射，关系型数据负责元数据，向量库负责语义检索 —— 这正是 RAG 的"结构化 + 非结构化"双存储设计。
