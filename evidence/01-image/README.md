# 01 镜像构建证据（4.2）

> 状态：待实机采集。把真实命令输出/截图放本目录。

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

## 观察结论模板（采集后填写）

- 后端镜像：多阶段（maven builder → JRE），标签 `g06-api:v1`，大小 ___ MB。
- 前端镜像：多阶段（node builder → nginx），标签 `g06-web:v1`，大小 ___ MB。
- 采集时间：___；来源：本机 docker build。
