# ============================================================================
# AI 智能知识库问答平台 - Spring Boot 后端镜像
# 多阶段构建：builder 用 JDK 21 编译打包，运行阶段仅保留 JRE，缩小镜像体积
# ============================================================================

# ---------- 阶段 1：构建 ----------
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build

# 先只复制 pom.xml，利用 Docker 层缓存：依赖不变时跳过重复下载
# 注意：build context 为项目根目录（见 compose.yaml），路径需带 backend/ 前缀
COPY backend/pom.xml ./
RUN mvn -B -q dependency:go-offline

# 再复制源码并打包（测试在 compose 环境外单独跑，这里跳过以加快构建）
COPY backend/src ./src
RUN mvn -B -q clean package -DskipTests

# ---------- 阶段 2：运行 ----------
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# curl 用于容器健康检查探针
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY --from=builder /build/target/ai-kb-qa-backend-1.0.0.jar /app/app.jar

# 上传目录（可由 compose 数据卷挂载持久化）
RUN mkdir -p /app/storage/uploads

EXPOSE 8080

ENV SERVER_PORT=8080 \
    FILE_STORAGE_DIR=/app/storage/uploads

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -fsS http://127.0.0.1:8080/api/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
