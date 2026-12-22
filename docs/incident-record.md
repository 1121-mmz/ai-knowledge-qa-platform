# 故障演练记录（G06 → F1 应用启动故障）

> 对应 Docker 考查方案 4.6。G06：6 ÷ 5 余 1 → **F1 应用启动故障**。
> ⚠️ 状态说明：K8s 尚未在虚拟机实机运行，本文为**演练方案 + 待填写字段**，不得编造命令输出。
> 实机执行后把真实输出填入，截图存 `evidence/07-incident/`。

## 事件编号：INC-G06-001

| 项目 | 内容 |
|---|---|
| 事件编号 | INC-G06-001 |
| 受影响服务 | g06-backend（Spring Boot 后端） |
| 故障类型 | F1 应用启动故障（CrashLoopBackOff） |
| 发现时间 | ___（实机填写） |
| 影响范围 | 前端问答/登录接口不可用；后端 Pod 反复重启 |

## 1. 业务现象

用户访问 `http://g06.course.local` 登录/提问失败，接口返回 502 或超时；后端无响应。

## 2. 状态检查

```bash
kubectl get pods -n enterprise-g06
# 期望观察：g06-backend-<hash> 状态 CrashLoopBackOff，RESTARTS 递增
```

实机输出：___

## 3. 日志 / Events 证据

```bash
kubectl logs deploy/g06-backend -n enterprise-g06 --timestamps | tail -50
kubectl describe pod -n enterprise-g06 | grep -A20 Events
kubectl get events --sort-by=.lastTimestamp -n enterprise-g06
```

关键错误行（实机填写）：___

## 4. 根因

制造方式：故意把 Backend 的 `DB_URL` 指向不存在的数据库名（或写错启动命令），使 Spring Boot 启动时连库失败、进程退出，K8s 反复重启容器 → CrashLoopBackOff。

根因结论：___（实机确认后填写）

## 5. 最小修复

```bash
# 删除错误的环境变量覆盖，回落到 ConfigMap 中的正确 DB_URL
kubectl set env deploy/g06-backend -n enterprise-g06 DB_URL-
```

（若采用写错启动命令的方式，则改为修正 command 字段。）

## 6. 恢复验证

```bash
kubectl rollout status deploy/g06-backend -n enterprise-g06
kubectl get pods -n enterprise-g06
curl -s http://g06.course.local/api/health
```

实机观察：Pod Running/Ready，健康检查 UP，接口恢复。输出：___

## 7. 预防措施

- 配置变更走 ConfigMap/Secret 版本管理，改前先 `kubectl diff` 预览。
- 对 Backend 配置 readinessProbe，连库失败时 Pod 不进入 Endpoint，避免流量打入。
- 上线前在 staging 环境验证数据库连接串；CI 中加配置校验。
- 保留 `kubectl rollout history`，出问题可快速 undo。

> 评分提示：只写"改了某个 YAML 就好了"不得分；必须写清业务现象 → 状态检查 → 证据 → 根因 → 最小修复 → 恢复验证 → 预防措施全链条。
