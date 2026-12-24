# 07 故障演练证据（4.6，G06 → F1 应用启动故障）

> 状态：✅ F1 注入演练已真实执行，产生真实 CrashLoopBackOff。G06：6 ÷ 5 余 1 → F1。
> 采用「故意写错 Backend 启动命令」方式。全链条见 `docs/incident-record.md`（INC-G06-001）、本目录 `真机故障复盘_G06.md`、原始输出 `f1-2026-12-24/原始输出.md`。

## 演练步骤

### 1. 制造故障：写错启动命令
```bash
kubectl patch deploy g06-backend -n enterprise-g06 --type=json \
  -p '[{"op":"add","path":"/spec/template/spec/containers/0/command","value":["java","-jar","/app/app-BROKEN.jar"]}]'
kubectl get pods -n enterprise-g06          # 新 Pod CrashLoopBackOff
```

### 2. 状态检查与证据
```bash
kubectl logs <故障Pod> -n enterprise-g06 --tail=20          # Unable to access jarfile
kubectl logs <故障Pod> -n enterprise-g06 --previous --tail=20
kubectl describe pod <故障Pod> -n enterprise-g06
kubectl get events -n enterprise-g06 --sort-by=.lastTimestamp
```

### 3. 最小修复与恢复验证
```bash
kubectl patch deploy g06-backend -n enterprise-g06 --type=json \
  -p '[{"op":"remove","path":"/spec/template/spec/containers/0/command"}]'
kubectl rollout status deploy/g06-backend -n enterprise-g06
kubectl get pods -n enterprise-g06
```

## 观察结论（详见 `真机故障复盘_G06.md`）

- 业务现象：写错启动命令后新 Pod CrashLoopBackOff，rollout 卡住；旧副本仍 Running，服务未断。
- Pod 状态：真实 CrashLoopBackOff（Exit Code 1、Restart 3、BackOff x8），日志 `Unable to access jarfile /app/app-BROKEN.jar`。
- 根因：启动命令指向不存在的 jar，JVM 立即退出；非镜像/调度问题。
- 最小修复：移除错误 command 回退镜像 ENTRYPOINT → rollout 成功。
- 恢复验证：全 Pod Ready、Endpoints 非空、`/api/health database=UP`。
- 补充发现：改 DB_URL 不崩溃（懒加载 + 健康探针只查状态码），故选写错启动命令方式。
- 脱敏：是；采集时间 2026-12-24 17:10~17:11。