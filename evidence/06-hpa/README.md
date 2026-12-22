# 06 HPA 证据（4.5）

> 状态：待实机采集。把真实命令输出/截图放本目录。

## 需提供的证据

```bash
kubectl get hpa -n enterprise-g06 | tee 01-hpa-before.log
kubectl describe hpa g06-backend-hpa -n enterprise-g06 | tee 02-hpa-describe.log
kubectl top pod -n enterprise-g06 | tee 03-top-before.log
kubectl top nodes | tee 04-top-nodes.log
```

压测脚本制造负载（Backend 有 `/api/health` 可压），观察副本 2→4：

```bash
# 在集群内跑，或用外部并发请求打 Ingress/NodePort
for i in $(seq 1 2000); do curl -s http://g06.course.local/api/health >/dev/null & done; wait
kubectl get hpa -n enterprise-g06 | tee 05-hpa-after.log
kubectl get pods -n enterprise-g06 | tee 06-pods-after.log
```

## 无法运行 metrics-server 时的替代方案（方案允许）

若本机确实无法运行 metrics-server，改交：HPA YAML + requests.cpu + dry-run 结果 + describe hpa 输出，并如实说明原因。

## 答辩要点（方案要求能区分四种情况）

未扩容时如何区分：① 负载不足；② metrics-server 异常；③ 配置错误；④ 集群资源不足。
结合 `describe hpa` 的 CONDITIONS 与 EVENTS 逐项判断。

## 观察结论模板（采集后填写）

- HPA 配置：minReplicas=2 / maxReplicas=4 / 目标 CPU 60%
- 压测前副本数 ___ → 压测后副本数 ___，CPU 利用率 ___
- 采集时间：___
