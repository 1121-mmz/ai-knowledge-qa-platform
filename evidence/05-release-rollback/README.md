# 05 发布与回滚证据（4.4）

> 状态：**部分采集**（2026-12-22 20:57:10 +0800 真机演练）。完整真实输出与结论见本目录 `真机采集记录_G06.md`；早期的 `真机采集(部分)_G06.md` 保留为过程材料。
> 已真实执行：v1→v2 发布、异常镜像发布、`rollout undo`、显式恢复 v1、history 变更；**未执行**手动 scale，且异常发布未出现 ImagePullBackOff（原因见记录第 3 节），未伪造输出。

## 需提供的证据

### A. 正常升级 v1 → v2（已执行）

```bash
kubectl set image deploy/g06-backend backend=g06-api:v2 -n enterprise-g06 | tee 01-set-image.log
kubectl rollout status deploy/g06-backend -n enterprise-g06 | tee 02-rollout-status.log
kubectl rollout history deploy/g06-backend -n enterprise-g06 | tee 03-history-before.log
```

### B. 制造一次异常发布并回滚（已执行；`describe pod`/`logs` 因新 Pod 未调度而无输出）

```bash
kubectl set image deploy/g06-backend backend=g06-api:vBAD -n enterprise-g06 | tee 04-bad-image.log
kubectl get pods -n enterprise-g06 | tee 05-bad-pods.log
kubectl logs deploy/g06-backend -n enterprise-g06 | tee 06-bad-logs.log
kubectl describe pod -n enterprise-g06 | tee 07-bad-describe.log
kubectl rollout undo deploy/g06-backend -n enterprise-g06 | tee 08-undo.log
kubectl rollout status deploy/g06-backend -n enterprise-g06 | tee 09-undo-status.log
```

### C. 手动扩缩容（待补做，资源充足机器上执行）

```bash
kubectl scale deploy/g06-backend --replicas=3 -n enterprise-g06 | tee 10-scale.log
kubectl get pods -n enterprise-g06 | tee 11-after-scale.log
```

## 观察结论（已填写，详见 `真机采集记录_G06.md`）

- v1→v2 升级：`set image` 成功；`rollout status` 因 `Insufficient cpu`、新副本无法调度而 `timed out waiting for the condition`（真实输出）。
- 异常发布：`g06-api:vBAD` 已设置；新 Pod 停在 `FailedScheduling`/Pending，**未出现模板预期的 ImagePullBackOff**；Events 为 `ScalingReplicaSet`、`SuccessfulCreate`、`FailedScheduling`。
- 回滚：`rollout undo` 成功，并真实输出"由 kubectl apply 管理的资源 undo 后不更新 last-applied-configuration"警告；随后显式 `set image ... g06-api:v1` 兜底，history 由 2/3/4 变为 2/3/6/7/8。
- 回滚后：镜像回到 `g06-api:v1`，核心 Pod 仍 Running，服务未中断（滚动发布保护机制）。
- 手动 scale：**未执行**（节点 CPU 已无余量），不填 2→3 的编造结果。
- 变更前/中/后状态：以 A6 / B2 / C4 / C5 的真实命令行状态输出代替截图。
- 采集时间：2026-12-22 20:57:10 +0800；脱敏：无密码/Token。
