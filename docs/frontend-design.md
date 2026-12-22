# 前端设计说明（frontend-design）

> 对应 MVVM 考查方案「提交物与目录」中的 `docs/frontend-design.md`。
> 内容：组件划分图、store 设计、接口调用约定，均基于 `frontend/src/` 真实代码。

## 1. 技术栈

Vue 3（Composition API + `<script setup>`）+ Vite + Vue Router 4 + Pinia + Axios + Element Plus（样式以自定义 CSS 为主）。JavaScript。

## 2. 目录结构

```
frontend/src/
├── api/client.js        Axios 统一封装（baseURL/超时/拦截器）
├── router/index.js      路由表 + 全局前置守卫 + meta 角色控制
├── stores/
│   ├── auth.js          登录态、Token、用户信息（localStorage 持久化）
│   └── app.js           侧边栏折叠、语言、角色字典（localStorage 持久化）
├── components/          8 个可复用组件
├── layouts/AppShell.vue 布局（侧边栏/顶栏/内容区）
├── views/               8 个业务页面 + NotFound.vue
├── utils/format.js      格式化工具
└── style.css
```

## 3. 组件划分图

```
App.vue
└── AppShell.vue (布局: 侧边栏 + 顶栏 + 内容区, 使用 <slot>)
    ├── PageHeader.vue   [props: title, subtitle] [<slot: actions>]
    ├── MetricCard.vue   [props: label, value, trend] [<slot: icon>]
    ├── EmptyState.vue   [props: text] [<slot: default>]
    ├── StatusPill.vue   [props: status]  文档状态 → 不同样式标签
    ├── ToastStack.vue   全局提示栈
    ├── (views/)
    │   ├── LoginView / DashboardView / ChatView
    │   ├── DocumentsView / UploadView / ReviewView
    │   ├── StatsView / UsersView / NotFoundView
    │   └── 复用 → ChatPage.vue (聊天主体)
    │             DocList.vue (文档列表)
    │             UploadPdf.vue (上传表单, 新增/编辑复用)
    └── composables/useToast.js
```

- 8 个可复用组件，均通过 `defineProps` / `defineEmits` 通信。
- `PageHeader`、`MetricCard`、`EmptyState`、`AppShell` 使用 `<slot>`（满足"至少 1 处插槽"）。
- `UploadPdf.vue` 同一表单组件复用于新增/编辑场景。
- 页面组件职责单一，无几百行巨型组件。

## 4. Pinia store 设计（2 个）

### 4.1 `stores/auth.js`（登录态）
- state：`token`、`user`
- 持久化：`localStorage` 存 `kbqa_token` / `kbqa_user`，刷新后保持登录
- actions：`login()`、`logout()`（退出清理 token 与 user）、`fetchMe()`
- getters：是否登录、当前角色

### 4.2 `stores/app.js`（全局 UI 与字典）
- state：`sidebarCollapsed`、`locale`
- 持久化：`localStorage` 存 `kbqa_sidebar_collapsed` / `kbqa_locale`
- `ROLE_LABELS` 角色字典 + `roleLabel(code)` 独立函数：把 ADMIN/KB_ADMIN/USER 映射为中文展示名，供各页面复用

## 5. 路由与守卫

- 嵌套路由：`/` 下挂各业务页，由 `AppShell.vue` 承载布局。
- 动态路由：文档详情等按 `:id` 传参（按需）。
- 懒加载：所有页面组件用 `() => import(...)`，满足"至少 1 处"。
- 全局前置守卫：无 Token 访问受保护页 → 跳登录并记 `redirect`，登录后回原页面；已登录访问 `/login` → 跳工作台。
- meta 角色控制：`meta.roles` 限制 ADMIN/KB_ADMIN 可见（上传、审核、统计、用户管理）。
- 404：`/:pathMatch(.*)*` → `NotFound.vue`。
- 说明：**前端守卫仅做体验优化，不能替代后端权限校验**（后端 JWT 拦截器 + 角色注解 + 资源所有权校验才是真正的防线）。

## 6. 接口调用约定（Axios 封装 `api/client.js`）

- `baseURL`：走环境变量 / Vite proxy；生产通过 Nginx 反代，前端用相对路径，同一份构建产物适配不同环境。
- 超时设置。
- 请求拦截器：自动在 `Authorization` 头携带 `Bearer <JWT>`。
- 响应拦截器：统一解包后端 `Result`（code/message/data/timestamp）；401 → 清登录态跳登录；403/500 → 统一提示。
- 列表与提交操作有 loading 状态；提交按钮防重复点击。
- 三种状态处理：加载中、空数据（`EmptyState`）、错误。

## 7. 体验与规范

- 表单校验规则与错误提示。
- 不同业务状态用不同样式标签（`StatusPill` 映射 6 种文档状态）。
- `npm run build` 成功；`docker/nginx/nginx.conf` 支持刷新不 404（try_files 回退 index.html）。
