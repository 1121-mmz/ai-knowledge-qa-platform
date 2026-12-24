# 03 K8s 部署证据（4.3）

> 状态：✅ 已采集。全部真实输出见本目录 `真机部署记录_G06.md`。

## 需提供的证据

```bash
kubectl apply --dry-run=client -f k8s/
kubectl get pods,svc,endpoints,pvc,hpa,ingress -n enterprise-g06
kubectl get pods -n ingress-nginx | grep controller
curl -s -o /dev/null -w "%{http_code}" -H "Host: g06.course.local" http://192.168.49.2/
kubectl exec deploy/g06-backend -n enterprise-g06 -- getent hosts g06-mysql
```

## 观察结论（详见 `真机部署记录_G06.md`）

- dry-run 14 项全部通过。
- backend 2/2、frontend 2/2、mysql 1/1 全 Ready；三 Service 有 ClusterIP；**三 Endpoints 非空**；PVC `g06-mysql-pvc` Bound 5Gi RWO。
- Ingress HOST `g06.course.local`、ADDRESS `192.168.49.2`，控制器 Running，经 Host 访问返回 200。
- Backend 通过 Service DNS `g06-mysql` 解析到 ClusterIP 连库，不写死 Pod IP。
- MySQL 单副本 + Recreate + RWO PVC；双探针；backend requests.cpu 200m。