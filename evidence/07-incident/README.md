# 07 故障演练证据（4.6，G06 → F1 应用启动故障）

> 状态：**已采集（真实故障复盘）**，2026-12-22 16:42 ~ 20:59。全链条复盘见本目录 `真机故障复盘_G06.md`，另见 `docs/incident-record.md`（事件编号 INC-G06-001）。
> G06：6 ÷ 5 余 1 → **F1 应用启动故障**（计划方式：故意写错 Backend 启动命令或数据库连接配置，使 Pod 进入 CrashLoopBackOff）。
> ⚠️ **注入演练未执行**：2 核 CPU 限额下新 Pod 必定停在 `FailedScheduling`，无法进入应用启动阶段；20:57 负载 30.52 且 apiserver 出现 TLS timeout，执行"改配置→再改回来"存在无法恢复的风险。原因详见 `真机故障复盘_G06.md` 第 0 节。**未填编造的 CrashLoopBackOff 或错误日志。**
> 替代交付：基于真实 Events（`NodeNotReady`/`Unhealthy`/`FailedScheduling`/`TaintManagerEviction`/`FailedGetResourceMetric`）的"业务现象 → 状态检查 → 证据 → 根因 → 最小修复 → 恢复验证 → 预防措施"全链条复盘。

## 演练步骤（保留供资源充足机器补做，本次未执行）

### 1. 制造故障：故意写错数据库连接配置

```bash
# 方式A：把 DB_URL 指向一个不存在的数据库名，让后端启动即失败
kubectl set env deploy/g06-backend -n enterprise-g06 DB_URL="jdbc:mysql://g06-mysql:3306/no_such_db?useSSL=false"
kubectl rollout status deploy/g06-backend -n enterprise-g06 --timeout=60s | tee 01-fault-rollout.log
kubectl get pods -n enterprise-g06 | tee 02-crashloop-pods.log
```

### 2. 状态检查与证据

```bash
kubectl describe pod -n enterprise-g06 | tee 03-describe.log
kubectl logs deploy/g06-backend -n enterprise-g06 --timestamps | tee 04-error-log.log
kubectl get events --sort-by=.lastTimestamp -n enterprise-g06 | tee 05-events.log
```

### 3. 最小修复与恢复验证

```bash
# 还原正确配置（从 ConfigMap 恢复）
kubectl set env deploy/g06-backend -n enterprise-g06 DB_URL- | tee 06-fix.log
kubectl rollout status deploy/g06-backend -n enterprise-g06 | tee 07-recover.log
kubectl get pods -n enterprise-g06 | tee 08-final-pods.log
```

## 完整记录

见 `真机故障复盘_G06.md` 与 `docs/incident-record.md`（事件编号 INC-G06-001）。

## 观察结论（已填写，详见 `真机故障复盘_G06.md` 第 9 节）

- 业务现象：负载高峰下探针超时、Pod 未 Ready、Endpoints 摘除风险、HPA 无法扩容。
- Pod 状态：真实观测为 `Unhealthy` + `NodeNotReady` + `FailedScheduling`，**未观测到 `CrashLoopBackOff`**（不伪造）。
- 根因：宿主资源争抢 + 2 核 CPU 限额 + metrics API 不可用叠加，非应用/数据库崩溃；逐层排除过程见复盘第 5 节。
- 最小修复：降宿主负载、缩副本/临时移除 HPA、修 4 个配置 bug、演练后显式恢复 v1 镜像（均为真实执行）。
- 恢复验证：node Ready、dry-run 全通过、三个 Endpoints 非空、PVC Bound、探针 200、HPA 可读取 scale。
- 是否脱敏：是；Events 中 `$MYSQL_ROOT_PASSWORD` 为变量引用。
- 采集时间：2026-12-22 16:42 ~ 20:59。
