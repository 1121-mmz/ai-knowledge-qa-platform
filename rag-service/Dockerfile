# ============================================================================
# AI 智能知识库问答平台 - FastAPI RAG 服务镜像
# 依赖 ChromaDB（本地持久化）与 Ollama（外部服务）
# 注意：不使用 main.py 的 __main__ 启动块（其硬编码 127.0.0.1 + reload），
#       改用 uvicorn 直接以 0.0.0.0 启动，供容器外部访问。
# ============================================================================

FROM python:3.11-slim
WORKDIR /app

ENV PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    OLLAMA_HOST=http://ollama:11434

# 先复制依赖清单，利用层缓存
COPY rag-service/requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt

COPY rag-service/main.py ./

# Chroma 向量库、上传目录由 compose 数据卷挂载持久化；这里先建占位目录
RUN mkdir -p /app/chroma_db /app/upload

EXPOSE 8000

HEALTHCHECK --interval=30s --timeout=15s --start-period=40s --retries=5 \
    CMD python -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8000/health', timeout=10)" || exit 1

CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
