# 01 镜像构建证据（4.2）

> 状态：✅ 已采集。真实 `docker images` / `docker history` 输出与观察结论见本目录 `真机采集记录_G06.md`。

## 需提供的证据

```bash
docker build -t g06-api:v1 -f backend/Dockerfile .
docker build -t g06-web:v1 -f frontend/Dockerfile .
docker images | grep g06
docker history g06-api:v1
docker history g06-web:v1
```

## 观察结论（详见 `真机采集记录_G06.md`）

- 后端镜像：多阶段（Maven/JDK 21 builder → `eclipse-temurin:21-jre-jammy`），标签 `g06-api:v1`/`v2`，496MB。
- 前端镜像：多阶段（`node:22-alpine` builder → `nginx:1.27-alpine`），标签 `g06-web:v1`，74.1MB。
- 镜像均带版本标签、无 latest；`docker history` 的跨阶段 COPY 实证多阶段。
- Dockerfile 无明文密码/Token；DB 口令与 JWT 密钥运行期环境变量注入。