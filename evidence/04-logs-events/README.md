# 04 日志与 Events 证据（4.4）

> 状态：待实机采集。把真实命令输出/截图放本目录。
> ⚠️ 脱敏要求：输出中不得出现真实密码、Token；如有需先替换再存档，并注明已脱敏。

## 需提供的证据

```bash
kubectl logs deploy/g06-backend -n enterprise-g06 --timestamps | tee 01-backend.log
kubectl logs deploy/g06-frontend -n enterprise-g06 --timestamps | tee 02-frontend.log
kubectl logs deploy/g06-mysql -n enterprise-g06 --timestamps | tee 03-mysql.log
kubectl get events --sort-by=.lastTimestamp -n enterprise-g06 | tee 04-events.log
kubectl get deployment,service,endpoints,pvc -n enterprise-g06 | tee 05-overview.log
```

关于 `--previous`：如容器未重启过，该命令无历史日志。若执行，需写明：

> `kubectl logs <pod> --previous` 返回 "previous terminated container not found"，原因是容器未发生重启，故无上一轮日志。

## 观察结论模板（采集后填写）

- 后端启动日志关键行（Spring Boot started、健康检查 UP）：___
- Events 最近事件与时间：___
- 是否脱敏：是；脱敏处理方式：___
- 采集时间：___
