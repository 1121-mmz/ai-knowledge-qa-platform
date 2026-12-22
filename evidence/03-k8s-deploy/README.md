# 03 K8s 部署证据（4.3）

> 状态：待实机采集。把真实命令输出/截图放本目录。

## 需提供的证据

1. dry-run 校验（提交前必须通过）：
   ```bash
   kubectl apply --dry-run=client -f k8s/ | tee 01-dry-run.log
   ```
2. 资源全貌（Pod Ready、Service ClusterIP、Endpoints 非空、PVC Bound）：
   ```bash
   kubectl get pods,svc,endpoints,pvc -n enterprise-g06 | tee 02-resources.log
   ```
3. Pod 详情（探针通过、镜像拉取成功、事件无异常）：
   ```bash
   kubectl describe pod -n enterprise-g06 | tee 03-describe-pod.log
   ```
4. Ingress Host 正确：
   ```bash
   kubectl get ingress -n enterprise-g06 | tee 04-ingress.log
   ```
5. Backend 通过 Service DNS 访问 MySQL（进 Pod 验证）：
   ```bash
   kubectl exec -n enterprise-g06 deploy/g06-backend -- getent hosts g06-mysql | tee 05-service-dns.log
   ```

## 观察结论模板（采集后填写）

- Pod 数量与状态：___（backend 2 副本、frontend 2 副本、mysql 1 副本，均 Running/Ready）
- Endpoints 非空：___；PVC 状态 Bound：___
- Ingress Host：`g06.course.local`，可访问：___
- 采集时间：___
