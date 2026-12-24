# 04 日志与 Events 证据（4.4）

> 状态：**已采集**（完整成功于 2026-12-22 20:53；20:56 复采）。真实输出见 `真机采集记录_G06.md`（全文附录）与 `真机输出_原始日志.txt`（111 行完整原始输出）。
> ⚠️ 脱敏要求：输出中不得出现真实密码、Token；如有需先替换再存档，并注明已脱敏。本目录输出已核对：无明文口令，`$MYSQL_ROOT_PASSWORD` 为变量引用。

## 需提供的证据（已真实执行）

```bash
kubectl logs deploy/g06-backend -n enterprise-g06 --timestamps | tee 01-backend.log
kubectl logs deploy/g06-frontend -n enterprise-g06 --timestamps | tee 02-frontend.log
kubectl logs deploy/g06-mysql -n enterprise-g06 --timestamps | tee 03-mysql.log
kubectl get events --sort-by=.lastTimestamp -n enterprise-g06 | tee 04-events.log
kubectl get deployment,service,endpoints,pvc -n enterprise-g06 | tee 05-overview.log
```

关于 `--previous`：如容器未重启过，该命令无历史日志。若执行，需写明：

> `kubectl logs <pod> --previous` 返回 "previous terminated container not found"，原因是容器未发生重启，故无上一轮日志。

## 观察结论（已填写，详见 `真机采集记录_G06.md` 第 5、7 节）

- 后端启动日志关键行：HikariPool-1 - Starting...（20:53）；早期另有 `Tomcat started on port 8080`、`Started KbQaApplication`、`HikariPool-1 - Added connection`。
- 前端日志：`kube-probe/1.37` 的 `"GET / HTTP/1.1" 200 1267` 密集出现，实证探针通过。
- MySQL 日志：`ready for connections. Version: '8.0.46' ... port: 3306`。
- Events 最近事件与时间：见记录第 6 节 EVENTS 段，含 `FailedScheduling Insufficient cpu`、`Unhealthy` 探针超时、`NodeNotReady`、`TaintManagerEviction`、`Sync ingress`、`FailedGetResourceMetric`。
- 是否脱敏：是；`docker compose config` 类证据的口令字段统一 `REDACTED`，Events 中仅为变量引用。
- 采集时间：2026-12-22 17:00（资源总览）、19:51（失败重试，如实保留）、20:53（完整成功）、20:56（复采）。
