# 运维操作记录（G06）

> 对应 Docker 考查方案 4.4：记录发布、回滚、手动扩缩容、日志采集、故障注入的变更前/中/后状态。
> 环境：Ubuntu 24.04 虚拟机 + minikube K8s v1.37.0（4 核 / 节点 2800MiB）+ Docker Compose。以下均为真实执行结果，脱敏（无密码/Token）。
> 原始输出见 `evidence/05-release-rollback/`、`evidence/07-incident/f1-2026-12-24/`、`evidence/02-compose/`。

## 记录 1：版本发布 v1 → v2

- 操作人：G06 部署组
- 变更前：`g06-backend` 镜像 `g06-api:v1`
- 操作命令：`kubectl set image deploy/g06-backend backend=g06-api:v2 -n enterprise-g06`
- 变更中：`deployment.apps/g06-backend image updated`；`rollout status` 成功
- 变更后：镜像 `g06-api:v2`，`rollout history` 新增 revision
- 结论：滚动升级生效，服务不中断
- 证据：`evidence/05-release-rollback/真机采集记录_G06.md` 第 1 节

## 记录 2：异常发布与回滚

- 变更：`kubectl set image deploy/g06-backend backend=g06-api:vBAD -n enterprise-g06`
- 观察：Pod `ErrImagePull → ImagePullBackOff → Back-off pulling image "g06-api:vBAD"`；旧副本仍 Running
- 回滚命令：`kubectl rollout undo deploy/g06-backend -n enterprise-g06`（输出 `rolled back`，含 kubectl apply 管理警告）
- 恢复验证：显式 `set image ... g06-api:v1` 兜底，镜像回到 v1，Pod Running
- 结论：异常发布 → Events 证据 → undo 回滚全链条闭环
- 证据：`evidence/05-release-rollback/真机采集记录_G06.md` 第 2/3 节

## 记录 3：手动扩缩容

- 变更前副本数：2（`g06-backend 2/2`）
- 操作：`kubectl scale deploy/g06-backend --replicas=3 -n enterprise-g06` → `scaled`
- 变更后：3/3 Ready（3 副本全 Running）
- HPA 交互：HPA 在管且低负载（`cpu 4%/60%`）时会把手动 scale reconcile 回 minReplicas=2；为稳定展示先摘 HPA、采证后恢复
- 结论：手动 scale 真实生效（2→3），并实证 HPA 自治机制
- 证据：`evidence/05-release-rollback/真机采集记录_G06.md` 第 4 节

## 记录 4：日志与 Events 采集

- 采集命令：`kubectl logs deploy/<name> --timestamps`、`kubectl get events --sort-by=.lastTimestamp`
- 是否脱敏：是（DB_PASSWORD/JWT_SECRET 均 secretKeyRef 引用）
- `--previous` 说明：未重启 Pod 无历史日志（返回 previous terminated container not found）；F1 故障重启 Pod 有历史日志 `Unable to access jarfile`
- 结论：日志/Events 带时间、已脱敏，正常生命周期 + HPA 缩容，无持续异常
- 证据：`evidence/04-logs-events/真机采集记录_G06.md`、`真机输出_原始日志.txt`

## 记录 5：HPA 观察

- 状态：metrics-server 正常，`get hpa` 真实指标 `cpu: 3%/60%`，`ScalingActive True / ValidMetricFound`
- 当前副本：2；低负载（3%<60%）维持 minReplicas=2（`All metrics below target`），属正常
- 结论：HPA min2/max4/CPU60% + requests.cpu=200m 有效；压测使 CPU>60% 可观察 2→4 扩容
- 证据：`evidence/06-hpa/真机采集记录_G06.md`

## 记录 6：F1 故障注入与修复（真实 CrashLoopBackOff）

- 变更前：backend 2/2 Ready
- 注入：`kubectl patch ... command=["java","-jar","/app/app-BROKEN.jar"]`
- 变更中：新 Pod `CrashLoopBackOff`、Restart 3、Exit Code 1、BackOff x8；旧 2 副本仍 Running（服务未断）
- 最小修复：`kubectl patch ... remove command` → `successfully rolled out`
- 恢复验证：全 Pod Ready、command 回退镜像 ENTRYPOINT、Endpoints 非空、`/api/health database=UP`
- 结论：F1 全链条真实闭环（INC-G06-001）
- 证据：`docs/incident-record.md`、`evidence/07-incident/f1-2026-12-24/原始输出.md`

## 记录 7：Compose 启动与数据持久验证

- 操作：`cp .env.example .env` → `docker compose config`（通过）→ `docker compose up -d --no-deps mysql backend frontend`
- 三服务：kbqa-backend / kbqa-frontend / kbqa-mysql 全 healthy
- 访问验证：`curl http://127.0.0.1:5173/` → 200；`curl http://127.0.0.1:5173/api/health` → database=UP
- 数据持久：重建前 sys_user=10 / chat_message=20 → `compose stop mysql && rm -f mysql && up -d mysql`（具名卷 `ai-kb-qa_mysql_data` 仍在）→ 重建后 10 / 20 不变
- 结论：Compose 三服务可启动、healthcheck/depends_on 生效、MySQL 具名卷数据持久验证通过
- 证据：`evidence/02-compose/真机采集记录_G06.md`