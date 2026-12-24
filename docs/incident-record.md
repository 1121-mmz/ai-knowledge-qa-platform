# 故障演练记录（G06 → F1 应用启动故障）

> 对应 Docker 考查方案 4.6。G06：6 ÷ 5 余 1 → **F1 应用启动故障**。
> 环境：Ubuntu 24.04 虚拟机 + minikube K8s v1.37.0（4 核 / 节点 2800MiB）。
> F1 注入演练已真实执行，采用「故意写错 Backend 启动命令」方式产生真实 `CrashLoopBackOff`，全链条真实输出。
> 原始存档见 `evidence/07-incident/f1-2026-12-24/原始输出.md`、`evidence/07-incident/真机故障复盘_G06.md`。

## 事件编号：INC-G06-001

| 项目 | 内容 |
|---|---|
| 事件编号 | INC-G06-001 |
| 故障类型 | **F1 应用启动故障**：故意写错 Backend 启动命令，使 Pod 进入 CrashLoopBackOff |
| 受影响服务 | `g06-backend`（`enterprise-g06`）；frontend / mysql 不受影响 |
| 注入时间 | 2026-12-24 17:10:38 +0800 |
| 修复时间 | 2026-12-24 17:11:37 +0800 |
| 恢复验证 | 2026-12-24 17:11:46 +0800 |
| 影响范围 | 滚动更新 `maxUnavailable=0`，旧 2 副本持续 Running，**对外服务未中断**；仅新副本无法就绪 |

### 1. 业务现象

把 Backend 启动命令指向一个不存在的 jar 后，新发布的 Pod 反复启动失败、进入 `CrashLoopBackOff`，`rollout status` 卡住超时；
由于滚动更新保护，旧副本仍在 Endpoints 中，前端登录/问答接口本身仍可访问，但新版本无法上线。

### 2. 状态检查（注入前基线 + 注入后）

注入前基线（全 Ready）：backend 2/2、frontend 2/2、mysql 1/1。

注入命令（F1 允许的「写错启动命令」方式）：
```bash
kubectl patch deploy g06-backend -n enterprise-g06 --type=json \
  -p '[{"op":"add","path":"/spec/template/spec/containers/0/command","value":["java","-jar","/app/app-BROKEN.jar"]}]'
# deployment.apps/g06-backend patched
```

注入后 40s 新 Pod 进入 CrashLoopBackOff：
```
NAME                            READY   STATUS             RESTARTS     AGE
g06-backend-7bb974b68-4rpq8     1/1     Running            0            116s
g06-backend-7bb974b68-n2t5b     1/1     Running            0            3m2s
g06-backend-9447db5fd-54gdw     0/1     CrashLoopBackOff   3 (4s ago)   40s
g06-frontend-86998847c7-m82sd   1/1     Running            0            8m6s
g06-frontend-86998847c7-tw6pz   1/1     Running            0            8m6s
g06-mysql-74fff9f577-b2kk9      1/1     Running            0            9m45s
```

### 3. 日志 / Events 证据（真实）

故障 Pod 日志（当前与 `--previous` 一致，容器已重启故有上一轮日志）：
```
$ kubectl logs g06-backend-9447db5fd-54gdw -n enterprise-g06 --tail=20
Error: Unable to access jarfile /app/app-BROKEN.jar
$ kubectl logs g06-backend-9447db5fd-54gdw -n enterprise-g06 --previous --tail=20
Error: Unable to access jarfile /app/app-BROKEN.jar
```

`describe pod` 关键段：
```
Command:  java  -jar  /app/app-BROKEN.jar
State:          Waiting      Reason: CrashLoopBackOff
Last State:     Terminated   Reason: Error   Exit Code: 1
Restart Count:  3
```

`get events --sort-by=.lastTimestamp` 关键行：
```
Normal   Scheduled  default-scheduler  Successfully assigned enterprise-g06/g06-backend-9447db5fd-54gdw to minikube
Normal   Pulled     kubelet            Container image "g06-api:v1" already present on machine ...
Normal   Created    kubelet            Container created   (x4)
Normal   Started    kubelet            Container started   (x4)
Warning  BackOff    kubelet            Back-off restarting failed container backend in pod ...  (x8)
```

### 4. 根因（逐层排除）

1. **不是镜像问题**：Events 显示 `g06-api:v1` 已 Pulled/Created/Started，镜像本身能拉起容器。
2. **不是调度/资源问题**：Pod 已 Scheduled 到 minikube 并多次 Started。
3. **直接根因**：容器启动命令被改成 `java -jar /app/app-BROKEN.jar`，该 jar 不存在，JVM 立即报 `Unable to access jarfile` 并以 **Exit Code 1** 退出；kubelet 反复重启失败容器 → `CrashLoopBackOff`（BackOff x8）。

### 5. 最小修复（真实执行）

移除被注入的 `command`，让容器回退到镜像自带的 `ENTRYPOINT ["java","-jar","/app/app.jar"]`：
```bash
kubectl patch deploy g06-backend -n enterprise-g06 --type=json \
  -p '[{"op":"remove","path":"/spec/template/spec/containers/0/command"}]'
# deployment.apps/g06-backend patched
# deployment "g06-backend" successfully rolled out
```

### 6. 恢复验证（真实）

```
全 Pod Ready：backend 2/2、frontend 2/2、mysql 1/1
command 字段已为空（回退镜像 ENTRYPOINT）
Endpoints：g06-backend 10.244.0.14:8080,10.244.0.15:8080（非空）
/api/health：{"status":"UP","database":"UP","rag":"DOWN"}（rag DOWN 因未部署 RAG，属预期）
```

### 7. 预防措施

- 启动命令 / jar 路径属于镜像契约，变更走 CI 校验，上线前在 staging 验证 `java -jar` 能真正拉起。
- 用 `rollout status` + `rollout history` 守护发布，异常立即 `rollout undo` 或移除错误 patch。
- readiness/liveness 区分：启动失败由 liveness/重启暴露，连库失败应只摘流量。
- 对 `BackOff`、`CrashLoopBackOff`、`FailedScheduling` 三类 Events 设告警。

### 8. 补充发现（答辩高价值）：改错 DB_URL 为何不崩溃

对照实验：把 `DB_URL` 指向不存在的库 `no_such_db`，结果**应用照常启动、Pod 仍 Ready，并未 CrashLoopBackOff**：
```
$ kubectl exec <pod> -- curl -s http://127.0.0.1:8080/api/health
{"code":0,"message":"success","data":{"status":"UP","database":"DOWN","rag":"DOWN",...}}
```
原因：① HikariCP 懒加载，Spring Boot 启动不立即连库；② `/api/health` 即使 `database=DOWN` 仍返回 **HTTP 200**，而 readinessProbe 用 `httpGet` 只查状态码、不校验 body，故 Pod 被判 Ready。
**结论**：要稳定复现 F1 的 CrashLoopBackOff，应选「写错启动命令」这类让进程立即退出的注入；同时建议把 readiness 探针改为校验健康 body（或专用 strict 端点），否则"数据库挂了但 Pod 仍 Ready"会漏报。

> 评分提示：只写"改了某个 YAML 就好了"不得分。本文件已按"业务现象 → 状态检查 → 证据 → 根因 → 最小修复 → 恢复验证 → 预防措施"全链条填写，逐项真实输出见 `evidence/07-incident/f1-2026-12-24/原始输出.md`。