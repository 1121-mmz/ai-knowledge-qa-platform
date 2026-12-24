# 02 Compose 证据（4.2）

> 状态：✅ 已采集。`docker compose config / up -d / ps / logs --timestamps` 真实执行，三核心服务 healthy、前端 200、反代后端 database=UP；
> **删除并重建 MySQL 容器后 sys_user=10 / chat_message=20 不变**（具名卷持久）。详见 `真机采集记录_G06.md`。
> 说明：完整 compose 含 Ollama（4B 模型约 2.5G）超虚拟机内存，故用 `--no-deps` 起考查要求的三核心服务；Ollama/RAG 为扩展服务，不在 4.2 三服务要求内。

## 需提供的证据

```bash
docker compose config
docker compose up -d --no-deps mysql backend frontend
docker compose ps
docker compose logs --timestamps
# 数据持久：
docker compose stop mysql && docker compose rm -f mysql && docker compose up -d mysql
docker compose exec -T mysql env MYSQL_PWD=*** mysql -uroot -N -e "SELECT COUNT(*) FROM ai_kb_qa.chat_message;"
```

## 观察结论（详见 `真机采集记录_G06.md`）

- 自定义网络 `kbqa-net`、MySQL 具名卷 `mysql_data`、环境变量注入、`depends_on: service_healthy` 有序启动。
- frontend/backend/mysql 三服务全 healthy；前端 `5173` 返回 200，经反代 `/api/health` database=UP。
- 删除并重建 MySQL 容器，具名卷 `ai-kb-qa_mysql_data` 仍在、行数不变，数据持久成立。
- 端口为联调发布 5173/8080/3307，生产建议只留前端由 nginx 反代（已如实说明）。