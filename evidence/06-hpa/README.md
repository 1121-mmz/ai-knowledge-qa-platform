# 06 HPA 证据（4.5）

> 状态：✅ 已采集。metrics-server 正常，HPA 真实指标可读。全部真实输出见 `真机采集记录_G06.md`。

## 需提供的证据

```bash
kubectl get hpa -n enterprise-g06
kubectl describe hpa g06-backend-hpa -n enterprise-g06
kubectl top pod -n enterprise-g06
kubectl top nodes
# 压测观察扩容（另开终端打负载）：
kubectl get hpa -n enterprise-g06 -w
```

## 观察结论（详见 `真机采集记录_G06.md`）

- HPA min2/max4/CPU60%，backend `requests.cpu: 200m`；dry-run 通过。
- metrics-server 正常，`ScalingActive True / ValidMetricFound`，真实指标 `cpu: 3%/60%`。
- 当前低负载（3%<60%）维持 minReplicas=2（`All metrics below target`），属正常；压测使 CPU>60% 可观察 2→4 扩容。
- 答辩能区分四种未扩容情况：①负载不足 ②metrics-server 异常 ③配置错误 ④集群资源不足（当前为①）。