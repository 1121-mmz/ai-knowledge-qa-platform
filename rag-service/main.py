from fastapi import FastAPI, Query, HTTPException, UploadFile, File, Form
from fastapi.responses import StreamingResponse
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
import ollama
import json
import time
import os
import chromadb
from pypdf import PdfReader
from langchain_text_splitters import RecursiveCharacterTextSplitter
from langchain_ollama import OllamaEmbeddings

app = FastAPI(title="知识库RAG服务")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)

SESSION_FILE = "sessions.json"
CHROMA_PATH = "./chroma_db"
UPLOAD_DIR = "./upload"
MODEL_NAME = "qwen:4b"
EMBED_MODEL = "nomic-embed-text"
MAX_HISTORY = 20
RETRIEVE_DISTANCE_THRESHOLD = 0.65

os.makedirs(CHROMA_PATH, exist_ok=True)
os.makedirs(UPLOAD_DIR, exist_ok=True)

# 容器化时 compose 会把宿主机文件绑定挂载到 /app/sessions.json。
# 若该路径被 Docker 意外创建为目录（宿主文件缺失时会发生），
# 直接 open() 会抛 IsADirectoryError，这里降级为使用目录内文件，避免会话写入失败。
if os.path.isdir(SESSION_FILE):
    SESSION_FILE = os.path.join(SESSION_FILE, "sessions.json")
    print(f"[warn] sessions.json 挂载为目录，已降级使用 {SESSION_FILE}")

embedding = OllamaEmbeddings(model=EMBED_MODEL)
chroma_client = chromadb.PersistentClient(path=CHROMA_PATH)
collection = chroma_client.get_or_create_collection(name="knowledge_base")
text_splitter = RecursiveCharacterTextSplitter(chunk_size=800, chunk_overlap=100)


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


class HistoryMessage(BaseModel):
    role: str
    content: str


class ChatAskRequest(BaseModel):
    sessionId: int | None = None
    kbId: int | None = None
    query: str
    history: list[HistoryMessage] = []


@app.get("/health")
def health():
    """健康检查。

    真实探测 Ollama 是否可用：容器编排依赖该端点决定 backend 何时启动，
    若只返回静态 ok，backend 会在 Ollama 未就绪时提前启动，导致上传/问答才暴露失败。
    Ollama 不可用时返回 503；调用方（后端 RagClient.health、验收脚本）均按状态码判断。
    """
    try:
        ollama.list()
    except Exception as e:
        raise HTTPException(status_code=503, detail=f"Ollama 不可用：{e}")
    return {"status": "ok", "model": MODEL_NAME, "embedding": EMBED_MODEL}


@app.post("/session/create")
def create_session():
    sid = str(int(time.time() * 1000)) + str(os.urandom(2).hex())
    session_store[sid] = {
        "title": "新对话",
        "messages": [{"role": "assistant", "content": "您好，请问有什么能帮助你的？"}],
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
    res.sort(key=lambda x: x["updatedAt"], reverse=True)
    return {"data": res}


@app.get("/session/msg/{sid}")
def get_session_msg(sid: str):
    if sid not in session_store:
        raise HTTPException(status_code=404, detail="会话不存在")
    return {"data": session_store[sid]["messages"]}


@app.delete("/session/delete/{sid}")
def del_session(sid: str):
    session_store.pop(sid, None)
    save_sessions(session_store)
    return {"ok": True}


@app.post("/upload")
async def upload_file(
    file: UploadFile = File(...),
    doc_id: str | None = Form(None),
    kb_id: str | None = Form(None),
    title: str | None = Form(None),
):
    filename = file.filename or "unknown"
    suffix = filename.rsplit(".", 1)[-1].lower() if "." in filename else ""
    if suffix not in ("pdf", "txt", "md"):
        raise HTTPException(status_code=400, detail="只支持 pdf/txt/md 格式")

    safe_name = f"{doc_id}_{filename}" if doc_id else filename
    save_path = os.path.join(UPLOAD_DIR, safe_name)
    with open(save_path, "wb") as f:
        f.write(await file.read())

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

    stamp = int(time.time() * 1000)
    try:
        vectors = embedding.embed_documents(contents)
    except Exception as e:
        raise HTTPException(
            status_code=500,
            detail=f"向量化失败（请确认 ollama 已拉取 {EMBED_MODEL} 模型）：{e}",
        )

    metadata_base = {
        "source": filename,
        "doc_id": doc_id or "",
        "kb_id": kb_id or "",
        "title": title or filename,
    }
    collection.add(
        embeddings=vectors,
        documents=contents,
        metadatas=[metadata_base.copy() for _ in contents],
        ids=[f"{doc_id or stamp}_{i}" for i in range(len(contents))],
    )
    return {
        "code": 200,
        "msg": f"{filename} 上传并入库成功",
        "chunk_count": len(contents),
    }


@app.get("/doc/list")
def doc_list():
    all_data = collection.get()
    sources = set()
    for meta in all_data.get("metadatas") or []:
        if meta and isinstance(meta.get("source"), str):
            sources.add(meta["source"])
    return {"data": list(sources)}


@app.delete("/doc/delete")
def delete_doc(doc_id: str | None = Query(None), source: str | None = Query(None)):
    if not doc_id and not source:
        raise HTTPException(status_code=400, detail="doc_id 或 source 至少提供一个")
    where = {"doc_id": doc_id} if doc_id else {"source": source}
    result = collection.get(where=where)
    ids = result.get("ids") or []
    if ids:
        collection.delete(ids=ids)
    return {"ok": True, "deleted": len(ids)}


@app.delete("/doc/clear")
def clear_all_doc():
    global collection
    chroma_client.delete_collection("knowledge_base")
    collection = chroma_client.get_or_create_collection(name="knowledge_base")
    return {"ok": True, "msg": "知识库已清空"}


def retrieve(query: str, kb_id: int | None = None):
    q_vec = embedding.embed_query(query)
    kwargs = {"query_embeddings": [q_vec], "n_results": 3}
    if kb_id is not None:
        kwargs["where"] = {"kb_id": str(kb_id)}
    return collection.query(**kwargs)


@app.post("/chat/ask")
def chat_ask(req: ChatAskRequest):
    started = int(time.time() * 1000)
    history = [m.model_dump() for m in req.history][-MAX_HISTORY:]

    try:
        retrieved = retrieve(req.query, req.kbId)
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"知识库检索失败：{e}")

    docs = (retrieved.get("documents") or [[]])[0]
    metas = (retrieved.get("metadatas") or [[]])[0]
    distances = (retrieved.get("distances") or [[]])[0]
    # 相似度门槛：检索到的最相近分块距离过大说明无依据，直接拒答转人工，
    # 不依赖模型措辞，避免幻觉答案和无关引用。
    if not docs or (distances and min(distances) > RETRIEVE_DISTANCE_THRESHOLD):
        answer = "知识库中暂未找到可支撑回答的内容，建议转人工处理。"
        return {
            "answer": answer,
            "grounded": False,
            "citations": [],
            "latencyMs": int(time.time() * 1000) - started,
        }

    context = "\n\n".join(docs)
    system_prompt = (
        "你是知识库智能问答助手。只能依据【知识库】内容作答。\n"
        "如果资料不足以回答问题，必须回答“知识库中暂未找到可支撑回答的内容”，不要猜造。\n"
        f"【知识库】\n{context}"
    )
    messages = (
        [{"role": "system", "content": system_prompt}]
        + history
        + [{"role": "user", "content": req.query}]
    )
    try:
        response = ollama.chat(model=MODEL_NAME, messages=messages, stream=False)
        answer = response.get("message", {}).get("content", "").strip()
    except Exception as e:
        raise HTTPException(status_code=502, detail=f"回答生成失败：{e}")

    refusal_markers = (
        "暂未找到",
        "没有相关",
        "无法从知识库",
        "没有足够依据",
        "无法提供",
        "无法回答",
        "不能回答",
        "无法确定",
        "无法判断",
        "不具备回答",
        "超出我的能力范围",
        "超出能力范围",
        "超出了我的能力",
        "能力范围",
        "没有找到",
        "未找到",
        "资料不足",
        "信息不足",
        "无法根据",
        "不能根据",
        "不在我的知识",
        "不在知识库",
        "无法给出",
        "不能给出",
        "建议转人工",
    )
    grounded = bool(answer) and not any(marker in answer for marker in refusal_markers)
    citations = []
    if grounded:
        for content, meta in zip(docs, metas):
            citations.append(
                {
                    "docId": int(meta["doc_id"]) if meta and meta.get("doc_id", "").isdigit() else None,
                    "source": (meta or {}).get("source", ""),
                    "title": (meta or {}).get("title", ""),
                    "snippet": content[:220],
                }
            )
    else:
        citations = []
        answer = answer or "知识库中暂未找到可支撑回答的内容，建议转人工处理。"

    result = {
        "answer": answer,
        "grounded": grounded,
        "citations": citations,
        "latencyMs": int(time.time() * 1000) - started,
    }
    sid = str(req.sessionId) if req.sessionId is not None else None
    if sid and sid in session_store:
        session_store[sid]["messages"].extend(
            [
                {"role": "user", "content": req.query},
                {"role": "assistant", "content": answer},
            ]
        )
        session_store[sid]["updatedAt"] = time.time()
        save_sessions(session_store)
    return result


@app.get("/chat/stream")
async def chat_stream(sessionId: str = Query(...), query: str = Query(...)):
    if sessionId not in session_store:
        raise HTTPException(status_code=404, detail="会话不存在")

    sess = session_store[sessionId]
    history = sess["messages"]
    is_first_question = not any(m.get("role") == "user" for m in history)
    history.append({"role": "user", "content": query})
    if is_first_question:
        title = query.strip().replace("\n", " ")
        sess["title"] = title[:20] + ("…" if len(title) > 20 else "")
    sess["updatedAt"] = time.time()
    save_sessions(session_store)

    context = ""
    try:
        retrieved = retrieve(query)
        docs = (retrieved.get("documents") or [[]])[0]
        if docs:
            context = "\n\n".join(docs)
    except Exception as e:
        context = f"（知识库检索失败：{e}）"

    system_prompt = (
        "你是知识库智能问答助手，请根据提供的【知识库】内容回答用户问题。\n"
        "若知识库中没有相关内容，请如实说明“知识库中暂未找到相关内容”，不要编造。\n"
        f"【知识库】\n{context}"
    )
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
                    yield f"data: {json.dumps(content, ensure_ascii=False)}\n\n"
        except Exception as e:
            full_answer = f"（回答生成失败：{e}）"
            yield f"data: {json.dumps(full_answer, ensure_ascii=False)}\n\n"
        finally:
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
