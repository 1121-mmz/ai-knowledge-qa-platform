# 运维手册 Runbook（G06）

> 对应 Docker 考查方案 4.3~4.6。命名：Namespace `enterprise-g06`、Host `g06.course.local`、镜像 `g06-*`。
> 本手册描述标准操作；证据采集见 `evidence/` 各目录。

## 1. 集群准备（一次性）

```bash
# Minikube 示例
minikube start --cpus=4 --memory=8192
minikube addons enable ingress
minikube addons enable metrics-server

# 真实 Secret（不要提交仓库）
kubectl create secret generic g06-secret -n enterprise-g06 \
  --from-literal=MYSQL_ROOT_PASSWORD='<真实密码>' \
  --from-literal=JWT_SECRET='<至少32字节密钥>'

# hosts 解析
#   C:\Windows\System32\drivers\etc\hosts 追加：127.0.0.1  g06.course.local
```

## 2. 构建与加载镜像

```bash
docker build -t g06-api:v1 -f backend/Dockerfile .
docker build -t g06-web:v1 -f frontend/Dockerfile .
minikube image load g06-api:v1
minikube image load g06-web:v1
```

## 3. 部署（按顺序）

```bash
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/nginx-configmap.yaml
kubectl apply -f k8s/pv-pvc.yaml
kubectl apply -f k8s/mysql.yaml
kubectl apply -f k8s/backend.yaml
kubectl apply -f k8s/frontend.yaml
kubectl apply -f k8s/ingress.yaml
kubectl apply -f k8s/hpa.yaml
# 注意：secret.example.yaml 仅示例，真实 Secret 用第1步 create 命令
```

## 4. 日常巡检

```bash
kubectl get pods,svc,endpoints,pvc,hpa -n enterprise-g06
kubectl get ingress -n enterprise-g06
kubectl top pod -n enterprise-g06
kubectl get events --sort-by=.lastTimestamp -n enterprise-g06
```

健康判定：所有 Pod Running/Ready；Endpoints 非空；PVC Bound；HPA 无 `<unknown>`；Ingress 可访问 `http://g06.course.local`。

## 5. 发布 / 回滚 / 扩缩容

```bash
# 发布新版本
kubectl set image deploy/g06-backend backend=g06-api:v2 -n enterprise-g06
kubectl rollout status deploy/g06-backend -n enterprise-g06
# 回滚
kubectl rollout undo deploy/g06-backend -n enterprise-g06
# 手动扩缩容
kubectl scale deploy/g06-backend --replicas=3 -n enterprise-g06
```

## 6. 故障排查套路（通用）

1. 业务现象 → 2. `kubectl get pods` 看状态 → 3. `describe pod` 看 Events/探针 →
4. `logs` 看异常 → 5. 定位根因 → 6. 最小修复 → 7. 恢复验证 → 8. 记入 incident-record。

## 7. 常见问题速查

| 现象 | 可能原因 | 检查命令 |
|---|---|---|
| Pod CrashLoopBackOff | 启动命令/配置错误 | `logs` + `describe` |
| Endpoints 为空 | selector 与标签不匹配 | `get svc,endpoints` + 对比 label |
| ImagePullBackOff | 镜像标签不存在/未 load | `describe pod` 看 Events |
| PVC Pending | PV/PVC 容量或访问模式不匹配 | `describe pvc` |
| HPA `<unknown>` | 缺 requests.cpu 或 metrics-server 异常 | `describe hpa` + `top` |
