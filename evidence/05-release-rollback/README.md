# 05 发布与回滚证据（4.4）

> 状态：待实机采集。把真实命令输出/截图放本目录。

## 需提供的证据

### A. 正常升级 v1 → v2

```bash
kubectl set image deploy/g06-backend backend=g06-api:v2 -n enterprise-g06 | tee 01-set-image.log
kubectl rollout status deploy/g06-backend -n enterprise-g06 | tee 02-rollout-status.log
kubectl rollout history deploy/g06-backend -n enterprise-g06 | tee 03-history-before.log
```

### B. 制造一次异常发布并回滚

```bash
# 故意用不存在的镜像标签，制造 ImagePullBackOff
kubectl set image deploy/g06-backend backend=g06-api:vBAD -n enterprise-g06 | tee 04-bad-image.log
kubectl get pods -n enterprise-g06 | tee 05-bad-pods.log
kubectl logs deploy/g06-backend -n enterprise-g06 | tee 06-bad-logs.log
kubectl describe pod -n enterprise-g06 | tee 07-bad-describe.log
# 回滚
kubectl rollout undo deploy/g06-backend -n enterprise-g06 | tee 08-undo.log
kubectl rollout status deploy/g06-backend -n enterprise-g06 | tee 09-undo-status.log
```

### C. 手动扩缩容

```bash
kubectl scale deploy/g06-backend --replicas=3 -n enterprise-g06 | tee 10-scale.log
kubectl get pods -n enterprise-g06 | tee 11-after-scale.log
```

## 观察结论模板（采集后填写）

- v1→v2 升级：rollout status 结果 ___
- 异常发布：Pod 状态 `ImagePullBackOff`，Events 关键行 ___
- 回滚后：副本恢复、Pod Running，镜像标签回到 ___
- 手动 scale：副本数 2→3，验证 ___
- 变更前/中/后状态截图：___
- 采集时间：___
