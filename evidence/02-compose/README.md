# 02 Compose 证据（4.2）

> 状态：**部分采集**（2026-12-22 20:56:13 +0800）。`docker compose config` 真实输出（密码字段已 `REDACTED`）与观察结论见本目录 `真机采集记录_G06.md`。
> Compose 编排**未在本机启动**（`docker compose ps` 为空），实际部署形态为 minikube/K8s；因此"重建 MySQL 容器验证数据持久"未执行，未伪造任何容器启动/日志输出。

## 需提供的证据

```bash
docker compose config > 01-compose-config.log      # 配置校验（已真实执行并脱敏）
docker compose up -d --build | tee 02-compose-up.log
docker compose ps | tee 03-ps.log                  # 已真实执行：空表
docker compose logs --timestamps | tee 04-logs.log
```

重点验证"删除并重建 MySQL 容器后数据仍在"（**待补做**）：

```bash
docker compose stop mysql
docker compose rm -f mysql
docker compose up -d mysql
docker compose exec mysql mysql -uroot -p$MYSQL_ROOT_PASSWORD -e "SELECT COUNT(*) FROM ai_kb_qa.chat_message;" | tee 05-data-persist.log
```

## 观察结论（已填写，详见 `真机采集记录_G06.md` 第 4 节）

- 服务组成：真实为 **6 个服务**（mysql / ollama / ollama-init / rag-service / backend / frontend），非模板所写"三服务"；`docker compose ps` 为空（Compose 未启动）。
- `depends_on: condition: service_healthy` 串联 mysql → rag-service → backend → frontend；健康检查只引用 `$MYSQL_ROOT_PASSWORD` 变量，无明文口令。
- MySQL 具名数据卷 `mysql_data:/var/lib/mysql` 声明存在（真实配置）；K8s 侧 `g06-mysql-pvc Bound 5Gi RWO` 为等效的真实持久化证据。
- 只对外暴露前端端口：**与真实配置不符**，实际发布 5173 / 8080 / 3307 / 11434，为联调便利，已在记录中如实指出。
- 重建 MySQL 容器后 chat_message 行数：**未实机验证**，不填数字。
- 采集时间：2026-12-22 20:56:13 +0800；脱敏：是。
