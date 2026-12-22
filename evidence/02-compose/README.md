# 02 Compose 证据（4.2）

> 状态：待实机采集。把真实命令输出/截图放本目录。

## 需提供的证据

```bash
docker compose config > 01-compose-config.log      # 配置校验
docker compose up -d --build | tee 02-compose-up.log
docker compose ps | tee 03-ps.log
docker compose logs --timestamps | tee 04-logs.log
```

重点验证"删除并重建 MySQL 容器后数据仍在"：

```bash
docker compose stop mysql
docker compose rm -f mysql
docker compose up -d mysql
docker compose exec mysql mysql -uroot -p$MYSQL_ROOT_PASSWORD -e "SELECT COUNT(*) FROM ai_kb_qa.chat_message;" | tee 05-data-persist.log
```

## 观察结论模板（采集后填写）

- 三服务（frontend/backend/mysql）状态：___
- MySQL 具名数据卷 `mysql_data` 挂载：___
- 重建 MySQL 容器后 chat_message 行数仍为 ___，证明数据持久。
- 只对外暴露前端端口：___
- 采集时间：___
