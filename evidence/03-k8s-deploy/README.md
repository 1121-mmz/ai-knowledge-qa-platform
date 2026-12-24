# 03 K8s 部署证据（4.3）

> 状态：**已采集**（2026-12-22 16:42 ~ 17:01；20:56 dry-run 复核）。全部真实输出与 4 个配置 bug 的修复记录见本目录 `真机部署记录_G06.md`。
> 下方命令清单保留供复核。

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

## 观察结论（已填写，详见 `真机部署记录_G06.md`）

- Pod 数量与状态：真机为 backend 1、frontend 1、mysql 1 各 1/1 Running/Ready（2 核 CPU 限额下缩为单副本；与模板"2/2/1 副本"的预期不同，属资源约束下的真实调整）。
- dry-run 14 项全部通过；Endpoints 三个全部非空；PVC `g06-mysql-pvc` Bound 5Gi RWO。
- Ingress Host：`g06.course.local`，ADDRESS `192.168.49.2`，已分配。
- 真实修复的 4 个 bug：MySQL command/args、探针路径与超时、resources 限额、nginx DNS；详见记录第 5 节。
- 采集时间：2026-12-22 16:42 ~ 17:01；20:56:42 全量 dry-run 复核。
