#!/bin/sh
# ============================================================================
# Ollama 模型预拉取脚本
# 由 compose 中的 ollama-init 服务执行一次，拉取 RAG 服务所需模型：
#   - qwen:4b           回答生成模型（main.py 中 MODEL_NAME）
#   - nomic-embed-text  向量嵌入模型（main.py 中 EMBED_MODEL）
# 模型缓存在 ollama_data 命名卷中，重启不会重复下载。
# ============================================================================
set -e

echo ">>> 等待 Ollama 服务就绪..."
until ollama list >/dev/null 2>&1; do
    echo "    Ollama 尚未就绪，3 秒后重试..."
    sleep 3
done

echo ">>> 拉取回答生成模型 qwen:4b（约 2.5GB，首次较慢）..."
ollama pull qwen:4b

echo ">>> 拉取向量嵌入模型 nomic-embed-text（约 270MB）..."
ollama pull nomic-embed-text

echo ">>> 已安装模型："
ollama list
echo ">>> 模型预拉取完成"
