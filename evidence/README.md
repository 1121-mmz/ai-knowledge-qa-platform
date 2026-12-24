# 证据采集目录（Docker 云容器与管理技术）

> 对应 Docker 考查方案 4.2~4.6 与第八章提交物清单。
> **状态（2026-12-22 20:59 更新）**：已在 Ubuntu 24.04 + minikube v1.37.0（docker driver，2 核 3.8G）虚拟机完成真机采集，
> 七类目录现均有 `真机*记录_G06.md`，其中带真实 `docker` / `kubectl` 输出；`04` 目录另存 111 行完整原始日志。
> **诚信原则**：所有命令输出均来自真实执行，失败、超时、TLS 抖动、资源不足等结果一律如实保留；
> 未执行的操作（如 F1 注入演练、Compose 容器重建验证、手动 scale）明确标注"未执行/未采集"，**绝不填充编造的输出**。

## 七类目录与评分对应

| 目录 | 评分点 | 状态 | 真实证据文件 |
|---|---|---|---|
| `01-image/` | 4.2 镜像构建（多阶段、版本标签） | 已采集 | `真机采集记录_G06.md`（docker images / docker history） |
| `02-compose/` | 4.2 Compose 配置、MySQL 数据持久 | 部分采集 | `真机采集记录_G06.md`（compose config 脱敏输出；ps 为空，容器重建验证未执行） |
| `03-k8s-deploy/` | 4.3 YAML dry-run、Pod Ready、Endpoints、PVC Bound、Ingress | 已采集 | `真机部署记录_G06.md` |
| `04-logs-events/` | 4.4 日志与 Events（脱敏、带时间） | 已采集 | `真机采集记录_G06.md` + `真机输出_原始日志.txt`（111 行） |
| `05-release-rollback/` | 4.4 发布 v1→v2、异常发布、rollout undo 回滚、手动 scale | 部分采集 | `真机采集记录_G06.md`（含 undo 警告）；原"部分"记录保留为过程材料 |
| `06-hpa/` | 4.5 HPA 扩容（min2/max4/CPU60%）、压测 | 已采集（替代方案） | `真机采集记录_G06.md`（含 20:56 复采与四种未扩容判据） |
| `07-incident/` | 4.6 故障演练（G06 → F1 应用启动故障） | 已采集（真实故障复盘） | `真机故障复盘_G06.md`（注入演练未执行，见该文件第 0 节） |

## 每份证据的通用要求（方案原文）

- 每份证据写明**来源、采集时间、观察结论**（各 `真机*记录_G06.md` 均已写明）。
- 日志与 Events 必须脱敏：不得出现真实密码、Token。`docker compose config` 中的 `DB_PASSWORD` / `JWT_SECRET` / `MYSQL_ROOT_PASSWORD` 已替换为 `REDACTED`；Events 里的 `$MYSQL_ROOT_PASSWORD` 为变量引用，不是明文口令。
- `--previous` 无历史日志时写明原因，不得伪造（见 04 目录第 3 节）。
- 文档与证据中的 Namespace（`enterprise-g06`）、Host（`g06.course.local`）、服务名（`g06-*`）保持一致。

## 环境限制与仍待补做项（如实列明）

真机为 2 核 CPU 的 VMware 虚拟机，宿主资源争抢导致 load average 在 4~52 间剧烈波动，出现过 apiserver `net/http: TLS handshake timeout`、`NodeNotReady`、`FailedScheduling: Insufficient cpu`、`FailedGetResourceMetric`。因此以下项目**未取得输出，也未伪造**：

1. `07-incident` 的 F1 注入演练（CrashLoopBackOff）：新 Pod 会因 CPU 不足停在 FailedScheduling，无法进入应用启动阶段；
2. `02-compose` 的 Compose 容器启动与"重建 MySQL 后行数仍在"验证：实际部署形态为 minikube/K8s，Compose 未启动；
3. `05-release-rollback` 的 `ImagePullBackOff` 事件与手动 `kubectl scale` 2→3：前者被 FailedScheduling 覆盖，后者在资源已满时无意义；
4. `06-hpa` 的压测扩容 2→4：metrics API 不可用且节点 CPU 无余量，按方案采用"HPA YAML + requests.cpu + dry-run + describe hpa"替代方案并说明四种判据。

上述命令清单均保留在各子目录 `README.md`，可在资源充足的机器上直接补做。

## 采集前置

见 `docs/K8s部署说明.md`：创建 Secret、构建并加载镜像、启用 ingress+metrics-server、配置 hosts。
