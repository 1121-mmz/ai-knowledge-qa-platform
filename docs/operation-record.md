# 运维操作记录（G06）

> 对应 Docker 考查方案 4.4：记录发布、回滚、手动扩缩容、日志采集的变更前/中/后状态。
> ⚠️ 状态说明：K8s 尚未在虚拟机实机运行，本文档为**操作记录模板 + 待填写字段**。
> 请在实机执行后把真实命令输出填入，并把截图存入 `evidence/05-release-rollback/`、`evidence/04-logs-events/`。
> 不得编造命令输出。

## 记录 1：版本发布 v1 → v2

- 时间：___
- 操作人：___
- 变更前：`kubectl get deploy -n enterprise-g06` 镜像 = `g06-api:v1`，副本 ___
- 操作命令：`kubectl set image deploy/g06-backend backend=g06-api:v2 -n enterprise-g06`
- 变更中：`kubectl rollout status ...` 输出 ___
- 变更后：`kubectl get pods` 状态 ___，`kubectl rollout history` 版本 ___
- 结论：___

## 记录 2：异常发布与回滚

- 时间：___
- 变更：故意发布 `g06-api:vBAD`（不存在的标签）
- 观察：Pod 状态 `ImagePullBackOff`，Events 关键行 ___
- 回滚命令：`kubectl rollout undo deploy/g06-backend -n enterprise-g06`
- 恢复验证：Pod Running，镜像回到 `g06-api:v1` ___
- 结论：___

## 记录 3：手动扩缩容

- 时间：___
- 变更前副本数：___
- 操作：`kubectl scale deploy/g06-backend --replicas=3 -n enterprise-g06`
- 变更后：Pod 数 ___，状态 ___
- 结论：___

## 记录 4：日志与 Events 采集

- 时间：___
- 采集命令：`kubectl logs ... --timestamps`、`kubectl get events --sort-by=.lastTimestamp`
- 是否脱敏：是（无密码/Token）
- `--previous` 无历史日志说明：___
- 结论：___

## 记录 5：HPA 观察

- 时间：___
- 压测前：副本 ___，CPU ___
- 压测后：副本 ___，CPU ___
- 结论：___
