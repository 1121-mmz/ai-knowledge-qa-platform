# Kubernetes 部署说明（G06）

> 对应《Docker 云容器与管理技术》考查方案 4.3~4.6。
> 命名约定：Namespace `enterprise-g06`、Ingress Host `g06.course.local`、
> 镜像 `g06-web:v1` / `g06-api:v1`、服务 `g06-frontend` / `g06-backend` / `g06-mysql`。

## 1. 清单清单（k8s/ 目录）

| 文件 | 资源 | 对应评分点 |
|---|---|---|
| `namespace.yaml` | Namespace | 4.3 Namespace |
| `configmap.yaml` | ConfigMap（非敏感配置） | 4.3 ConfigMap |
| `secret.example.yaml` | Secret 示例（仓库只提交示例） | 4.3 Secret |
| `pv-pvc.yaml` | PV + PVC（RWO，hostPath） | 4.3 PV/PVC、MySQL RWO |
| `mysql.yaml` | MySQL Deployment(1 副本, Recreate) + Service | 4.3 MySQL 部署 |
| `backend.yaml` | Backend Deployment(2 副本, requests/limits, 双探针) + Service | 4.3 Backend、探针、资源 |
| `frontend.yaml` | Frontend Deployment(2 副本, 双探针) + Service | 4.3 Frontend、探针 |
| `nginx-configmap.yaml` | nginx 配置覆盖（反代指向 g06-backend，SSE 不缓冲） | Service DNS 访问 |
| `ingress.yaml` | HTTP Ingress（g06.course.local） | 4.3 Ingress |
| `hpa.yaml` | Backend HPA（min2/max4/CPU 60%） | 4.5 HPA |

## 2. 部署前准备

```bash
# 1) 从示例创建真实 Secret（密码/密钥不要提交仓库）
kubectl create namespace enterprise-g06 --dry-run=client -o yaml | kubectl apply -f -
kubectl create secret generic g06-secret -n enterprise-g06 \
  --from-literal=MYSQL_ROOT_PASSWORD='你的数据库密码' \
  --from-literal=JWT_SECRET='你的JWT密钥(至少32字节)'

# 2) 构建镜像并加载进集群（minikube 示例；kind 用 kind load docker-image）
docker build -t g06-api:v1 -f backend/Dockerfile .
docker build -t g06-web:v1 -f frontend/Dockerfile .
minikube image load g06-api:v1
minikube image load g06-web:v1

# 3) 启用 Ingress 与 metrics-server（HPA 依赖指标）
minikube addons enable ingress
minikube addons enable metrics-server

# 4) 本机 hosts 解析
#   Windows: C:\Windows\System32\drivers\etc\hosts 追加一行
#   127.0.0.1  g06.course.local
```

## 3. 语法校验（无需集群即可执行）

```bash
kubectl apply --dry-run=client -f k8s/
```

> 说明：已在 Ubuntu 24.04 + minikube K8s v1.37.0（`--cpus=4 --memory=2800`）虚拟机真实部署并采集运行证据，见 `evidence/03-k8s-deploy/`。
> `kubectl apply --dry-run=client -f k8s/` 14 项通过，三服务 Pod Ready、Endpoints 非空、PVC Bound、Ingress 经 Host 访问 200。**所有命令输出均真实采集，不得伪造。**

## 4. 部署顺序

```bash
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/secret.example.yaml   # 仅示例；实际用上面 create secret 的命令
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/nginx-configmap.yaml
kubectl apply -f k8s/pv-pvc.yaml
kubectl apply -f k8s/mysql.yaml
kubectl apply -f k8s/backend.yaml
kubectl apply -f k8s/frontend.yaml
kubectl apply -f k8s/ingress.yaml
kubectl apply -f k8s/hpa.yaml
```

## 5. 证据采集清单（到集群后逐项截图，写清来源与时间）

| 编号 | 命令 | 期望观察 |
|---|---|---|
| 03-k8s-deploy | `kubectl get pods,svc,endpoints,pvc -n enterprise-g06` | Pod Running/Ready；Service 有 ClusterIP；Endpoints 非空；PVC Bound |
| 03-k8s-deploy | `kubectl describe pod -n enterprise-g06` | 探针通过、镜像拉取成功、事件无异常 |
| 03-k8s-deploy | `kubectl get ingress -n enterprise-g06` | Host = g06.course.local |
| 04-logs-events | `kubectl logs deploy/g06-backend -n enterprise-g06` | 后端启动日志（无密码/Token） |
| 04-logs-events | `kubectl get events --sort-by=.lastTimestamp -n enterprise-g06` | 事件按时间排序，脱敏 |
| 05-release-rollback | `kubectl set image deploy/g06-backend backend=g06-api:v2 -n enterprise-g06` + `rollout status/history/undo` | v1→v2 升级、异常回滚 |
| 06-hpa | `kubectl get hpa -n enterprise-g06` + 压测脚本 | 副本 2→4 扩容；metrics-server 正常 |
| 07-incident | 按组号 G06：6 ÷ 5 余 1 → **F1 应用启动故障** | 故意写错启动命令 → CrashLoopBackOff → 最小修复 → 恢复验证 |

## 6. 关键设计说明（答辩可讲）

- **为什么 MySQL 用 Recreate + 单副本**：RWO 卷只能被单节点读写挂载，滚动更新会出现两个 Pod 争抢同一 PVC；教学简化为单副本 + Recreate。
- **Service DNS 访问**：Backend 通过 `g06-mysql:3306` 访问数据库，不写死 Pod IP；前端反代通过 `g06-backend:8080`，由 `nginx-configmap.yaml` 覆盖镜像内写死的 `backend:8080`。
- **requests.cpu 是 HPA 前提**：利用率 = 实际用量 / requests，没有 requests 就无法计算利用率，HPA 会显示 `<unknown>`。
- **双探针分工**：readinessProbe 失败只摘除 Endpoint（不重启）；livenessProbe 失败才重启容器。启动慢的服务用 initialDelaySeconds 留出缓冲。
- **Secret 不入库**：仓库只提交 `secret.example.yaml`，真实密钥用 `kubectl create secret` 在集群内创建，避免泄露。
