# 05 发布与回滚证据（4.4）

> 状态：✅ 已采集。完整真实输出见 `真机采集记录_G06.md`：v1→v2 发布、异常发布 ImagePullBackOff、rollout undo 回滚、手动 scale 2→3。

## 需提供的证据

```bash
# A. 正常升级
kubectl set image deploy/g06-backend backend=g06-api:v2 -n enterprise-g06
kubectl rollout status deploy/g06-backend -n enterprise-g06
kubectl rollout history deploy/g06-backend -n enterprise-g06
# B. 异常发布 + 回滚
kubectl set image deploy/g06-backend backend=g06-api:vBAD -n enterprise-g06
kubectl get pods -n enterprise-g06
kubectl get events -n enterprise-g06 --sort-by=.lastTimestamp
kubectl rollout undo deploy/g06-backend -n enterprise-g06
# C. 手动扩缩容
kubectl scale deploy/g06-backend --replicas=3 -n enterprise-g06
kubectl get pods -n enterprise-g06 -l app=g06-backend
```

## 观察结论（详见 `真机采集记录_G06.md`）

- v1→v2：`set image` 触发滚动更新，`rollout status` 成功，`history` 记录 revision。
- 异常发布：`g06-api:vBAD` 真实产生 `ErrImagePull → ImagePullBackOff → Back-off pulling image`；旧副本仍 Running，服务未断。
- 回滚：`rollout undo` 成功（含 kubectl apply 管理警告），显式恢复 v1，镜像回到 v1。
- 手动 scale：2→3 真实生效（3/3 Ready）；并实证 HPA 在管时手动 scale 会被 reconcile（低负载 `All metrics below target`）。