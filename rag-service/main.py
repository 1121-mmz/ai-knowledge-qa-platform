from fastapi import FastAPI, Query, HTTPException, UploadFile, File
from fastapi.responses import StreamingResponse
from fastapi.middleware.cors import CORSMiddleware
import ollama
import json
import time
import os
import chromadb
from pypdf import PdfReader
from langchain_text_splitters import RecursiveCharacterTextSplitter
from langchain_ollama import OllamaEmbeddings

app = FastAPI(title="知识库RAG服务")

# ========== CORS（前端 Vite 端口跨域访问必需） ==========
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)

# ========== 持久化配置 ==========
SESSION_FILE = "sessions.json"
CHROMA_PATH = "./chroma_db"
UPLOAD_DIR = "./upload"
MODEL_NAME = "qwen:4b"           # 对话模型
EMBED_MODEL = "nomic-embed-text"  # 向量模型
MAX_HISTORY = 20                  # 多轮对话最多携带的历史消息条数

os.makedirs(CHROMA_PATH, exist_ok=True)
os.makedirs(UPLOAD_DIR, exist_ok=True)

# ========== 向量库初始化 ==========
embedding = OllamaEmbeddings(model=EMBED_MODEL)
chroma_client = chromadb.PersistentClient(path=CHROMA_PATH)
collection = chroma_client.get_or_create_collection(name="knowledge_base")

# ========== 会话持久化（json 文件） ==========
def load_sessions():
    try:
        if os.path.exists(SESSION_FILE):
            with open(SESSION_FILE, "r", encoding="utf-8") as f:
                data = json.load(f)
                return data if isinstance(data, dict) else {}
    except Exception:
        pass
    return {}


def save_sessions(data):
    with open(SESSION_FILE, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)


session_store = load_sessions()


# ========== 会话接口（持久化到 json） ==========
@app.post("/session/create")
def create_session():
    sid = str(int(time.time() * 1000)) + str(os.urandom(2).hex())
    session_store[sid] = {
        "title": "新对话",
        "messages": [
            {"role": "assistant", "content": "您好，请问有什么能帮助你的？"}
        ],
        "updatedAt": time.time(),
    }
    save_sessions(session_store)
    return {"sessionId": sid, "title": "新对话"}


@app.get("/session/list")
def list_session():
    res = [
        {
            "sessionId": sid,
            "title": info.get("title", "新对话"),
            "updatedAt": info.get("updatedAt", 0),
        }
        for sid, info in session_store.items()
    ]
    # 最近对话排在前面
    res.sort(key=lambda x: x["updatedAt"], reverse=True)
    return {"data": res}


@app.get("/session/msg/{sid}")
def get_session_msg(sid: str):
    if sid not in session_store:
        raise HTTPException(status_code=404, detail="会话不存在")
    return {"data": session_store[sid]["messages"]}


@app.delete("/session/delete/{sid}")
def del_session(sid: str):
    if sid in session_store:
        del session_store[sid]
        save_sessions(session_store)
    return {"ok": True}


# ========== RAG 文档上传、入库 ==========
text_splitter = RecursiveCharacterTextSplitter(chunk_size=800, chunk_overlap=100)


@app.post("/upload")
async def upload_file(file: UploadFile = File(...)):
    filename = file.filename or "unknown"
    suffix = filename.rsplit(".", 1)[-1].lower() if "." in filename else ""
    if suffix not in ("pdf", "txt", "md"):
        raise HTTPException(status_code=400, detail="只支持 pdf/txt/md 格式")

    save_path = os.path.join(UPLOAD_DIR, filename)
    with open(save_path, "wb") as f:
        f.write(await file.read())

    # 解析文本
    try:
        if suffix == "pdf":
            reader = PdfReader(save_path)
            full_text = "\n".join((page.extract_text() or "") for page in reader.pages)
        else:
            with open(save_path, "r", encoding="utf-8") as f:
                full_text = f.read()
    except Exception as e:
        os.remove(save_path)
        raise HTTPException(status_code=400, detail=f"文档解析失败：{e}")

    contents = [c for c in text_splitter.split_text(full_text) if c.strip()]
    if not contents:
        raise HTTPException(status_code=400, detail="未解析到有效文本")

    # 用时间戳前缀避免同名文件重复上传时 id 冲突
    stamp = int(time.time() * 1000)
    try:
        vectors = embedding.embed_documents(contents)
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"向量化失败（请确认 ollama 已拉取 {EMBED_MODEL} 模型）：{e}")

    collection.add(
        embeddings=vectors,
        documents=contents,
        metadatas=[{"source": filename} for _ in contents],
        ids=[f"{stamp}_{filename}_{i}" for i in range(len(contents))],
    )
    return {"code": 200, "msg": f"{filename} 上传并入库成功", "chunk_count": len(contents)}


# ========== 文档列表、清空知识库 ==========
@app.get("/doc/list")
def doc_list():
    all_data = collection.get()
    sources = set()
    metas = all_data.get("metadatas")
    if metas is not None:
        for meta in metas:
            if meta and isinstance(meta.get("source"), str):
                sources.add(meta["source"])
    return {"data": list(sources)}


@app.delete("/doc/clear")
def clear_all_doc():
    global collection
    chroma_client.delete_collection("knowledge_base")
    collection = chroma_client.get_or_create_collection(name="knowledge_base")
    return {"ok": True, "msg": "知识库已清空"}


# ========== 流式 RAG 问答（多轮对话 + 历史记忆） ==========
@app.get("/chat/stream")
async def chat_stream(sessionId: str = Query(...), query: str = Query(...)):
    if sessionId not in session_store:
        raise HTTPException(status_code=404, detail="会话不存在")

    sess = session_store[sessionId]
    history = sess["messages"]

    # 是否是首次提问（用来决定是否用问题当标题）
    is_first_question = not any(m.get("role") == "user" for m in history)

    # 记录用户问题
    history.append({"role": "user", "content": query})

    if is_first_question:
        title = query.strip().replace("\n", " ")
        sess["title"] = title[:20] + ("…" if len(title) > 20 else "")
    sess["updatedAt"] = time.time()
    save_sessions(session_store)

    # 1. 检索向量库 top3
    context = ""
    try:
        q_vec = embedding.embed_query(query)
        retrieve_res = collection.query(query_embeddings=[q_vec], n_results=3)
        docs = retrieve_res.get("documents", [[]])
        if docs and docs[0]:
            context = "\n\n".join(docs[0])
    except Exception as e:
        context = f"（知识库检索失败：{e}）"

    system_prompt = (
        "你是知识库智能问答助手，请根据提供的【知识库】内容回答用户问题。\n"
        "要求：\n"
        "1. 优先基于知识库内容作答；\n"
        "2. 若知识库中没有相关内容，请如实说明“知识库中暂未找到相关内容”，不要编造；\n"
        "3. 结合对话上下文进行多轮回答。\n"
        f"【知识库】\n{context}"
    )

    # 2. 多轮对话：携带最近 N 条历史（含刚刚加入的用户问题），防止上下文溢出
    recent = history[-MAX_HISTORY:]
    messages = [{"role": "system", "content": system_prompt}] + list(recent)

    def event_generator():
        full_answer = ""
        try:
            stream = ollama.chat(model=MODEL_NAME, messages=messages, stream=True)
            for chunk in stream:
                content = chunk.get("message", {}).get("content", "")
                if content:
                    full_answer += content
                    # 用 JSON 编码，避免换行/引号破坏 SSE 协议
                    yield f"data: {json.dumps(content, ensure_ascii=False)}\n\n"
        except Exception as e:
            full_answer = f"（回答生成失败：{e}）"
            yield f"data: {json.dumps(full_answer, ensure_ascii=False)}\n\n"
        finally:
            # 正常结束、出错、客户端中断时都尽量保存已生成内容
            if full_answer:
                history.append({"role": "assistant", "content": full_answer})
                sess["updatedAt"] = time.time()
                save_sessions(session_store)
        yield "data: [DONE]\n\n"

    return StreamingResponse(
        event_generator(),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"},
    )


if __name__ == "__main__":
    import uvicorn
    uvicorn.run("main:app", host="127.0.0.1", port=8000, reload=True)
