# 04 日志与 Events 证据（4.4）

> 状态：✅ 已采集。真实输出见 `真机采集记录_G06.md` 与 `真机输出_原始日志.txt`。
> 脱敏：无明文口令/Token，`DB_PASSWORD`/`JWT_SECRET` 为 secretKeyRef 引用。

## 需提供的证据（已真实执行）

```bash
kubectl logs deploy/g06-backend -n enterprise-g06 --timestamps
kubectl logs deploy/g06-frontend -n enterprise-g06 --timestamps
kubectl logs deploy/g06-mysql -n enterprise-g06 --timestamps
kubectl get events -n enterprise-g06 --sort-by=.lastTimestamp
kubectl get deployment,service,endpoints,pvc -n enterprise-g06
```

## 观察结论（详见 `真机采集记录_G06.md`）

- 后端：`Tomcat started on port 8080`、`Started KbQaApplication`、`HikariPool-1 - Start completed`。
- 前端：`kube-probe/1.37` 的 `GET / 200` 密集出现，探针通过。
- MySQL：`ready for connections. Version: '8.0.46'`。
- Events 按时间排序：正常容器生命周期 + HPA `All metrics below target` 缩容；无持续 FailedScheduling/ImagePullBackOff/CrashLoopBackOff。
- `--previous`：未重启 Pod 无历史日志（写明原因）；故障重启 Pod 见 07 目录。