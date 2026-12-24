# 证据采集目录（Docker 云容器与管理技术）

> 对应 Docker 考查方案 4.2~4.6 与第八章提交物清单。
> 环境：Ubuntu 24.04 虚拟机 + minikube K8s v1.37.0（docker driver，**4 核 / 节点 2800MiB**）+ Docker Compose。
> 所有命令输出均为真实执行；日志与 Events 已脱敏（无明文密码/Token），每份证据带来源、采集时间、观察结论。
> 命名一致：Namespace `enterprise-g06`、Ingress Host `g06.course.local`、镜像 `g06-api:v1`/`g06-web:v1`、服务 `g06-frontend`/`g06-backend`/`g06-mysql`、PVC `g06-mysql-pvc`。

## 七类目录与评分对应

| 目录 | 评分点 | 状态 | 证据文件 |
|---|---|---|---|
| `01-image/` | 4.2 镜像构建（多阶段、版本标签） | ✅ | `真机采集记录_G06.md`（docker images / history） |
| `02-compose/` | 4.2 Compose 编排、MySQL 数据持久 | ✅ | `真机采集记录_G06.md`（config / 三服务 healthy / 删重建 MySQL 数据不变） |
| `03-k8s-deploy/` | 4.3 dry-run、Pod Ready、Endpoints、PVC Bound、Ingress、Service DNS | ✅ | `真机部署记录_G06.md` |
| `04-logs-events/` | 4.4 日志与 Events（脱敏、带时间） | ✅ | `真机采集记录_G06.md` + `真机输出_原始日志.txt` |
| `05-release-rollback/` | 4.4 发布 v1→v2、异常发布 ImagePullBackOff、rollout undo、手动 scale | ✅ | `真机采集记录_G06.md` |
| `06-hpa/` | 4.5 HPA（min2/max4/CPU60%）、真实指标 | ✅ | `真机采集记录_G06.md` |
| `07-incident/` | 4.6 故障演练（G06 → F1 应用启动故障，真实 CrashLoopBackOff） | ✅ | `真机故障复盘_G06.md` + `f1-2026-12-24/原始输出.md` |

## 当前运行状态（一览）

- K8s：backend 2/2、frontend 2/2、mysql 1/1 全 Ready；三 Service 有 ClusterIP；**三 Endpoints 非空**；PVC `Bound 5Gi RWO`。
- Ingress：`g06-ingress` HOST `g06.course.local`、ADDRESS `192.168.49.2`，控制器 Running，**经 Host 访问返回 200**。
- HPA：`g06-backend-hpa` min2/max4，metrics-server 正常，真实指标 `cpu: 1%/60%`（低负载维持 2 副本）。
- Compose：kbqa-backend / kbqa-frontend / kbqa-mysql 三服务全 healthy；具名卷 `ai-kb-qa_mysql_data` 数据持久。
- `kubectl apply --dry-run=client -f k8s/` 14 项通过。

## 每份证据的通用要求（方案原文）

- 每份证据写明**来源、采集时间、观察结论**。
- 日志与 Events 脱敏：不得出现真实密码、Token；口令字段以 `REDACTED` 或 secretKeyRef 变量引用呈现。
- `--previous` 无历史日志时写明原因，不得伪造。
- 文档与证据中的 Namespace、Host、服务名保持一致。

## 采集前置

见 `docs/K8s部署说明.md`：创建 Secret、构建并加载镜像、启用 ingress + metrics-server、配置 hosts。