# 01 镜像构建证据（4.2）

> 状态：**已采集**（2026-12-22 20:56:13 +0800）。真实 `docker images` / `docker history` 输出与观察结论见本目录 `真机采集记录_G06.md`。
> 下方命令清单保留供复核；`docker build` 的逐层构建日志未单独留存，已在记录末尾如实说明，未补写编造日志。

## 需提供的证据

1. 两个镜像构建成功（至少一个多阶段）：
   ```bash
   docker build -t g06-api:v1 -f backend/Dockerfile . | tee 01-backend-build.log
   docker build -t g06-web:v1 -f frontend/Dockerfile . | tee 02-frontend-build.log
   ```
2. 镜像标签与体积（证明不是全 latest、证明多阶段瘦身）：
   ```bash
   docker images | grep g06 | tee 03-images-list.log
   ```
3. 镜像内无敏感信息：贴出 Dockerfile 中环境变量来自运行期注入的说明。

## 观察结论（已填写，详见 `真机采集记录_G06.md` 第 5 节）

- 后端镜像：多阶段（Maven/JDK 21 builder → `eclipse-temurin:21-jre-jammy`），标签 `g06-api:v1`、`g06-api:v2`，496MB。
- 前端镜像：多阶段（`node:22-alpine` builder → `nginx:1.27-alpine`），标签 `g06-web:v1`，74.1MB。
- 三个镜像均带明确版本标签，无 `latest`；`docker history` 中 `COPY /build/target/...`、`COPY /app/dist` 实证跨阶段复制。
- Dockerfile 无明文密码/Token；DB 口令与 JWT 密钥由运行期环境变量注入，compose config 证据已脱敏。
- 采集时间：2026-12-22 20:56:13 +0800；来源：虚拟机本机 docker（Docker 29.7.2）。
