# 07 故障演练证据（4.6，G06 → F1 应用启动故障）

> 状态：待实机采集。把真实命令输出/截图放本目录。
> G06：6 ÷ 5 余 1 → **F1 应用启动故障**：故意写错 Backend 启动命令或数据库连接配置，使 Pod 进入 CrashLoopBackOff。

## 演练步骤（真实执行后存档）

### 1. 制造故障：故意写错数据库连接配置

```bash
# 方式A：把 DB_URL 指向一个不存在的数据库名，让后端启动即失败
kubectl set env deploy/g06-backend -n enterprise-g06 DB_URL="jdbc:mysql://g06-mysql:3306/no_such_db?useSSL=false"
kubectl rollout status deploy/g06-backend -n enterprise-g06 --timeout=60s | tee 01-fault-rollout.log
kubectl get pods -n enterprise-g06 | tee 02-crashloop-pods.log
```

### 2. 状态检查与证据

```bash
kubectl describe pod -n enterprise-g06 | tee 03-describe.log
kubectl logs deploy/g06-backend -n enterprise-g06 --timestamps | tee 04-error-log.log
kubectl get events --sort-by=.lastTimestamp -n enterprise-g06 | tee 05-events.log
```

### 3. 最小修复与恢复验证

```bash
# 还原正确配置（从 ConfigMap 恢复）
kubectl set env deploy/g06-backend -n enterprise-g06 DB_URL- | tee 06-fix.log
kubectl rollout status deploy/g06-backend -n enterprise-g06 | tee 07-recover.log
kubectl get pods -n enterprise-g06 | tee 08-final-pods.log
```

## 完整记录

见 `docs/incident-record.md`（事件编号 INC-G06-001）。

## 观察结论模板（采集后填写）

- 业务现象：前端问答/登录接口不可用，Pod 反复重启
- Pod 状态：`CrashLoopBackOff`，Restart 次数 ___
- 根因：DB_URL 指向不存在的数据库，Spring Boot 启动连库失败
- 最小修复：删除错误的环境变量覆盖，回落到 ConfigMap 正确值
- 恢复验证：Pod Running，健康检查 UP，接口恢复
- 采集时间：___
