#!/bin/bash
# ============================================================================
# MySQL 首次启动初始化脚本
# 由 compose 挂载到 /docker-entrypoint-initdb.d/，仅在数据卷为空时执行一次。
# 按依赖顺序导入：建表 -> 索引 -> 后端状态补丁 -> 演示种子数据。
# 不导入 100 万级数据生成脚本（03_generate_data.sql），避免启动过慢；
# 如需压测数据，可在容器启动后手动导入。
# ============================================================================
set -e

echo ">>> 初始化数据库 ai_kb_qa ..."

# 显式指定 utf8mb4 客户端字符集：这些 SQL 脚本内部没有 SET NAMES，
# 默认客户端字符集（latin1）会导致中文表注释与种子数据（如角色名）乱码。
MYSQL_CMD="mysql -uroot -p${MYSQL_ROOT_PASSWORD} --default-character-set=utf8mb4"

$MYSQL_CMD < /docker-entrypoint-initdb.d/sql/01_schema.sql
echo "    [1/4] 建表完成（15 表）"

$MYSQL_CMD < /docker-entrypoint-initdb.d/sql/02_indexes.sql
echo "    [2/4] 索引创建完成"

$MYSQL_CMD < /docker-entrypoint-initdb.d/sql/06_backend_workflow_patch.sql
echo "    [3/4] 后端文档状态补丁完成"

$MYSQL_CMD < /docker-entrypoint-initdb.d/sql/07_backend_seed.sql
echo "    [4/4] 演示种子数据完成"

echo ">>> 数据库初始化完成"
