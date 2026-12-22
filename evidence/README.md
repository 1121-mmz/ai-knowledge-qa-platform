# 证据采集目录（Docker 云容器与管理技术）

> 对应 Docker 考查方案 4.2~4.6 与第八章提交物清单。
> ⚠️ **重要诚信说明**：本目录当前只有采集模板与命令清单，**没有真实 kubectl / docker 运行输出**。
> 因为开发环境未安装 kubectl / minikube / docker，K8s 部分尚未在虚拟机实机运行。
> 按考查方案"伪造日志或证据，该项记 0 分"的规定，这里**绝不填充编造的命令输出**。
> 请在有 minikube/kind 的机器上按各子目录 README 的命令实际执行，把真实输出/截图存入对应目录。

## 七类目录与评分对应

| 目录 | 评分点 | 状态 |
|---|---|---|
| `01-image/` | 4.2 镜像构建（多阶段、版本标签） | 待实机采集 |
| `02-compose/` | 4.2 Compose 三服务启动、重建 MySQL 数据持久 | 待实机采集 |
| `03-k8s-deploy/` | 4.3 YAML dry-run、Pod Ready、Endpoints、PVC Bound、Ingress | 待实机采集 |
| `04-logs-events/` | 4.4 日志与 Events（脱敏、带时间） | 待实机采集 |
| `05-release-rollback/` | 4.4 发布 v1→v2、异常发布、rollout undo 回滚、手动 scale | 待实机采集 |
| `06-hpa/` | 4.5 HPA 扩容（min2/max4/CPU60%）、压测 | 待实机采集 |
| `07-incident/` | 4.6 故障演练（G06 → F1 应用启动故障） | 待实机采集 |

## 每份证据的通用要求（方案原文）

- 每份证据写明**来源、采集时间、观察结论**。
- 日志与 Events 必须脱敏：不得出现真实密码、Token。
- `--previous` 无历史日志时写明原因，不得伪造。
- 文档与证据中的 Namespace（`enterprise-g06`）、Host（`g06.course.local`）、服务名（`g06-*`）保持一致。

## 采集前置

见 `docs/K8s部署说明.md`：创建 Secret、构建并加载镜像、启用 ingress+metrics-server、配置 hosts。
