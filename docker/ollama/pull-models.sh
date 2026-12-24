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

pull_if_missing() {
    model="$1"
    if ollama list | grep -q "^${model}"; then
        echo ">>> 模型 $model 已存在，跳过拉取"
    else
        echo ">>> 拉取模型 $model（首次较慢）..."
        ollama pull "$model"
    fi
}

# 回答生成模型 qwen:4b（约 2.5GB）与向量嵌入模型 nomic-embed-text（约 270MB）
# 若通过 ollama_data 卷复用了已有模型，这里会自动跳过，避免重复下载。
pull_if_missing "qwen:4b"
pull_if_missing "nomic-embed-text"

echo ">>> 已安装模型："
ollama list
echo ">>> 模型预拉取完成"
