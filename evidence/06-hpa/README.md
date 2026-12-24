# 06 HPA 证据（4.5）

> 状态：**已采集（方案允许的替代方案）**，2026-12-22 17:01:21 首次、20:56:42 HPA 恢复与复采。全部真实输出见本目录 `真机采集记录_G06.md`（含 20:56 补采章节与四种未扩容判据）。
> 因 metrics API 不可用且节点 CPU 无余量，压测扩容 2→4 未取得，按方案采用"HPA YAML + requests.cpu + dry-run + describe hpa"替代，**未伪造压测数据**。

## 需提供的证据

```bash
kubectl get hpa -n enterprise-g06 | tee 01-hpa-before.log
kubectl describe hpa g06-backend-hpa -n enterprise-g06 | tee 02-hpa-describe.log
kubectl top pod -n enterprise-g06 | tee 03-top-before.log
kubectl top nodes | tee 04-top-nodes.log
```

压测脚本制造负载（Backend 有 `/api/health` 可压），观察副本 2→4（**待补做**）：

```bash
# 在集群内跑，或用外部并发请求打 Ingress/NodePort
for i in $(seq 1 2000); do curl -s http://g06.course.local/api/health >/dev/null & done; wait
kubectl get hpa -n enterprise-g06 | tee 05-hpa-after.log
kubectl get pods -n enterprise-g06 | tee 06-pods-after.log
```

## 无法运行 metrics-server 时的替代方案（方案允许，本目录采用）

已交付：HPA YAML 关键配置、`requests.cpu: 200m`、全量 dry-run 结果、`describe hpa` 与 `kubectl top` 的真实输出，并在 `真机采集记录_G06.md` 中如实说明 `error: Metrics API not available` 的原因。

## 答辩要点（方案要求能区分四种情况）

未扩容时如何区分：① 负载不足；② metrics-server 异常；③ 配置错误；④ 集群资源不足。
结合 `describe hpa` 的 CONDITIONS 与 EVENTS 逐项判断——**逐项判据表及本环境命中情况见 `真机采集记录_G06.md` 第 4 节**（本环境同时命中 ② 与 ④）。

## 观察结论（已填写）

- HPA 配置：minReplicas=2 / maxReplicas=4 / 目标 CPU 60%，`requests.cpu: 200m`；20:56 已 `kubectl apply -f k8s/hpa.yaml` 恢复创建。
- 压测前/后副本数均为 2（未扩容），CPU 利用率 `<unknown>/60%`；`ScalingActive False / FailedGetResourceMetric`，`AbleToScale True / SucceededGetScale`。
- 采集时间：2026-12-22 17:01:21、20:56:42 +0800。
