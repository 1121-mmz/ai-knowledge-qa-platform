# ============================================================================
# AI 智能知识库问答平台 - Vue 3 前端镜像
# 多阶段构建：builder 用 Node 22 编译静态资源，运行阶段用 nginx 托管
# VITE_API_BASE_URL 是编译期变量，通过 build-arg 注入（浏览器端访问后端地址）
# 构建上下文为项目根目录（见 compose.yaml），因此资源路径均带 frontend/ 前缀
# ============================================================================

# ---------- 阶段 1：构建静态资源 ----------
FROM node:22-alpine AS builder
WORKDIR /app

# 先复制依赖清单，利用层缓存
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

# 注入后端 API 地址（构建时固化到产物中）
# 默认用同源相对路径 /api，由 nginx 反向代理到后端，规避浏览器跨域限制
ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}

COPY frontend/ ./
RUN npm run build

# ---------- 阶段 2：nginx 托管 ----------
FROM nginx:1.27-alpine

# 自定义配置：支持 Vue Router history 模式路由回退
COPY docker/nginx/nginx.conf /etc/nginx/conf.d/default.conf

# 从构建阶段复制打包产物
COPY --from=builder /app/dist /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=5 \
    CMD wget -q -O - http://127.0.0.1/ >/dev/null 2>&1 || exit 1
