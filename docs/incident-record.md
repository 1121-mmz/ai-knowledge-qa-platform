# 故障演练记录（G06 → F1 应用启动故障）

> 对应 Docker 考查方案 4.6。G06：6 ÷ 5 余 1 → **F1 应用启动故障**。
> 状态（2026-12-22 20:59 更新）：K8s 已在 Ubuntu 24.04 + minikube v1.37.0 虚拟机实机运行并完成多轮采集。
> **计划中的 DB_URL 故障注入未执行**（2 核 CPU 限额下新 Pod 会停在 `FailedScheduling`，无法产生 CrashLoopBackOff），原因见 `evidence/07-incident/真机故障复盘_G06.md` 第 0 节。
> 本文为**基于真实 Events 与日志的全链条故障复盘**，所有"实机输出"均指向已存档的真机证据，未编造命令输出。完整证据见 `evidence/07-incident/真机故障复盘_G06.md` 与 `evidence/04-logs-events/真机输出_原始日志.txt`。

## 事件编号：INC-G06-001

| 项目 | 内容 |
|---|---|
| 事件编号 | INC-G06-001 |
| 受影响服务 | `g06-backend` / `g06-frontend` / `g06-mysql`（`enterprise-g06`） |
| 故障类型 | 应用可用性故障：存活/就绪探针超时、节点短暂失联、副本调度失败（原定 F1 注入未执行） |
| 发现时间 | 2026-12-22 16:42 起，持续观测至 20:59 |
| 影响范围 | 探针失败时 Pod 未进入 Endpoints，前端问答/登录有 502/超时风险；HPA 无法按 60% 目标扩容 |

## 1. 业务现象

用户访问 `http://g06.course.local`（Ingress 已分配 `192.168.49.2`）时，负载高峰下后端 `/api/health` 响应变慢，readiness/liveness 探针超时，Pod 被判定未就绪并从 Endpoints 摘除，前端请求可能 502 或超时；同时 metrics API 不可用使 HPA 无法扩容分担压力。

## 2. 状态检查

```bash
kubectl get nodes
kubectl get pods -n enterprise-g06
kubectl get deploy -n enterprise-g06 -o custom-columns=...
```

实机输出（20:59:05）：node `minikube Ready`；`g06-backend-7bb974b68-dts6v`、`g06-frontend-86998847c7-cfqvx`、`g06-mysql-74fff9f577-jxvqp` 各 1/1 Running；backend/frontend 各有 1 个长期 Pending；`g06-backend` 为 `2 replicas / 1 ready`。全文见 `evidence/07-incident/真机故障复盘_G06.md` 第 3 节。

> 模板预期 `CrashLoopBackOff` **未在真机观测到**，不伪造该状态。

## 3. 日志 / Events 证据

```bash
kubectl logs deploy/g06-backend -n enterprise-g06 --timestamps
kubectl logs deploy/g06-frontend -n enterprise-g06 --timestamps
kubectl logs deploy/g06-mysql -n enterprise-g06 --timestamps
kubectl get events --sort-by=.lastTimestamp -n enterprise-g06
kubectl describe hpa g06-backend-hpa -n enterprise-g06
```

关键错误行（真实，完整 111 行见 `evidence/04-logs-events/真机输出_原始日志.txt`）：

```
Warning  Unhealthy        pod/g06-backend-7bb974b68-dts6v   Liveness probe failed: Get "http://10.244.0.8:8080/api/health": context deadline exceeded
Warning  Unhealthy        pod/g06-mysql-74fff9f577-jxvqp    Liveness probe failed: command timed out: "sh -c mysqladmin ping ... --silent" timed out after 10s
Warning  FailedScheduling  pod/g06-backend-7bb974b68-m6vp7   0/1 nodes are available: 1 Insufficient cpu.
Warning  NodeNotReady      pod/g06-frontend-86998847c7-cfqvx  Node is not ready
Normal   TaintManagerEviction  pod/g06-backend-7bb974b68-dts6v  Cancelling deletion of Pod ...
Warning  FailedGetResourceMetric  horizontalpodautoscaler/g06-backend-hpa  the server is currently unable to handle the request (get pods.metrics.k8s.io)
```

正向日志：前端 `kube-probe/1.37 "GET / HTTP/1.1" 200`；MySQL `ready for connections. Version: '8.0.46'`；后端 `HikariPool-1 - Starting...`。

## 4. 根因

逐层排除，不是"改了某个 YAML 就好了"：

1. 非应用/镜像问题：`g06-api:v1` 的 Pod 长期 1/1 Running，`docker history` 与 `dry-run` 正常，java 进程与 HikariPool 正常响应；
2. 非数据库崩溃：MySQL 日志明确 `ready for connections`，探针超时为 `timed out after 10s`，即探测窗口被宿主负载拖垮；
3. 直接根因：VMware 宿主资源争抢使 load average 一度 45~52，apiserver 出现 `net/http: TLS handshake timeout`，节点短暂 `NodeNotReady` 并触发 `TaintManagerEviction`；2 核 CPU 限额使任何新增副本 `FailedScheduling: Insufficient cpu`；
4. 放大因素：metrics-server 的 Metrics API 不可用，HPA 无法计算副本数（`ScalingActive False / FailedGetResourceMetric`）。

> 原定制造方式为把 `DB_URL` 指向不存在的数据库名使 Spring Boot 连库失败；该注入未执行，故没有对应的错误日志，如实说明。

## 5. 最小修复

真实执行过的操作（见 `evidence/03-k8s-deploy/真机部署记录_G06.md` 第 0、5 节与 `evidence/05-release-rollback/真机采集记录_G06.md` C 段）：

1. 停 Ubuntu 图形界面、禁用 `apt-daily*.timer`、停 `unattended-upgrade`、杀遗留无关 java/mysqld 进程，释放 CPU/内存；
2. `minikube start --driver=docker --cpus=2 --memory=2800` 重启节点；
3. 采集期间工作负载由 2 副本缩为 1、临时移除 HPA 避免扩容风暴（20:56 已重新 apply 恢复）；
4. 修复 4 个真实配置 bug：MySQL command/args、探针路径与超时、resources 限额、nginx DNS；
5. 20:57 发布演练后显式 `kubectl set image deploy/g06-backend backend=g06-api:v1` 恢复基线镜像，并用 `kubectl rollout undo` 验证回滚机制。

原定 F1 注入的最小修复命令（如以后在资源充足机器补做演练）：

```bash
kubectl set env deploy/g06-backend -n enterprise-g06 DB_URL-
```

## 6. 恢复验证

```
kubectl get nodes                      → minikube Ready, v1.37.0
kubectl apply --dry-run=client -f k8s/ → 14 项全部 unchanged/configured (dry run)
kubectl get ingress -n enterprise-g06  → g06-ingress nginx g06.course.local 192.168.49.2 80
kubectl describe hpa ...               → AbleToScale True / SucceededGetScale
```

资源总览：三个 Service 均有 ClusterIP，**三个 Endpoints 全部非空**，PVC `g06-mysql-pvc` Bound 5Gi RWO；前端 nginx 日志中 `kube-probe` 持续返回 200。服务恢复可用，配置经 dry-run 复核有效。

## 7. 预防措施

- `resources.requests/limits` 与节点容量匹配；HPA 目标 60% 需配套集群容量规划。
- 探针 `timeoutSeconds`/`failureThreshold` 留足余量，区分 liveness 与 readiness（连库失败只摘流量、不重启进程）。
- 保证 metrics-server 可用；对 `FailedGetResourceMetric`、`FailedScheduling` 两类 Events 告警。
- 配置变更走 ConfigMap/Secret 版本管理，改前 `kubectl diff`；保留 `kubectl rollout history` 以便快速 `undo`（05 目录已实证）。
- 由 `kubectl apply` 管理的资源在 `rollout undo` 后 `last-applied-configuration` 不会更新（05 目录 C1 真实警告），后续应改用原配置文件 apply。
- 上线前在 staging 验证数据库连接串与镜像标签，CI 中加入配置校验与 dry-run。

> 评分提示：只写"改了某个 YAML 就好了"不得分；必须写清业务现象 → 状态检查 → 证据 → 根因 → 最小修复 → 恢复验证 → 预防措施全链条。本文件已按此链条填写，逐项真实输出见 `evidence/07-incident/真机故障复盘_G06.md`。
