<template>
  <div class="chat-container">
    <!-- 左侧会话栏 -->
    <div class="sidebar">
      <button class="new-chat-btn" @click="handleNewSession">+ 新建对话</button>

      <div class="session-toolbar">
        <label class="select-all" @click="toggleSelectAll">
          <span class="session-check" :class="{ checked: allSelected }"></span>
          <span>全选</span>
        </label>
        <button v-if="selectedSids.length" class="batch-del" @click="batchDelete">
          删除({{ selectedSids.length }})
        </button>
      </div>

      <div class="session-list">
        <div
          v-for="item in sessionList"
          :key="item.sessionId"
          class="session-item"
          :class="{ active: currentSid === item.sessionId }"
          @click="switchSession(item.sessionId)"
        >
          <span
            class="session-check"
            :class="{ checked: selectedSids.includes(item.sessionId) }"
            @click.prevent.stop="toggleSelect(item.sessionId)"
          ></span>
          <span class="session-title" :title="item.title">{{ item.title }}</span>
          <button
            class="session-del"
            title="删除该对话"
            @click.stop="deleteSession(item.sessionId)"
          >×</button>
        </div>
        <div v-if="sessionList.length === 0" class="empty-tip">暂无历史对话</div>
      </div>
    </div>

    <!-- 右侧聊天区 -->
    <div class="chat-main">
      <div class="msg-box" ref="msgRef">
        <div
          v-for="(msg, index) in msgList"
          :key="index"
          class="msg-item"
          :class="msg.role"
        >
          <div class="msg-bubble">{{ msg.content }}</div>
        </div>
        <div v-if="loading" class="msg-item assistant">
          <div class="msg-bubble loading">正在思考中…</div>
        </div>
      </div>
      <div class="input-area">
        <input
          v-model="inputText"
          placeholder="请输入问题，回车发送…"
          :disabled="!currentSid"
          @keydown.enter="sendMsg"
        />
        <button @click="sendMsg" :disabled="loading || !currentSid">发送</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted } from 'vue'

const baseUrl = 'http://127.0.0.1:8000'

const sessionList = ref([])
const currentSid = ref('')
const msgList = ref([])
const inputText = ref('')
const loading = ref(false)
const msgRef = ref(null)
const selectedSids = ref([])
let eventSource = null

// 滚动到底部
const scrollBottom = async () => {
  await nextTick()
  if (msgRef.value) {
    msgRef.value.scrollTop = msgRef.value.scrollHeight
  }
}

// 当前会话是否为“空对话”（还没有任何用户提问）
const isEmptyConversation = () => !msgList.value.some((m) => m.role === 'user')

// 获取会话列表（保留当前选中状态）
const fetchSessionList = async () => {
  try {
    const res = await fetch(`${baseUrl}/session/list`)
    const json = await res.json()
    sessionList.value = json.data || []
  } catch (e) {
    console.error('获取会话列表失败：', e)
  }
}

// 切换会话（点击历史对话后能接着聊）
const switchSession = async (sid) => {
  closeSSE()
  loading.value = false
  currentSid.value = sid
  try {
    const res = await fetch(`${baseUrl}/session/msg/${sid}`)
    if (!res.ok) throw new Error(res.status)
    const json = await res.json()
    msgList.value = json.data || []
  } catch (e) {
    console.error('加载会话消息失败：', e)
    msgList.value = []
  }
  inputText.value = ''
  scrollBottom()
}

// 新建会话：当前若已是空对话，则直接复用，不重复新建
const handleNewSession = async () => {
  closeSSE()
  loading.value = false
  if (currentSid.value && isEmptyConversation()) {
    inputText.value = ''
    scrollBottom()
    return
  }
  try {
    const res = await fetch(`${baseUrl}/session/create`, { method: 'POST' })
    const data = await res.json()
    await fetchSessionList()
    await switchSession(data.sessionId)
  } catch (e) {
    console.error('新建会话失败：', e)
  }
}

// ========== 多选删除 ==========
const allSelected = computed(
  () => sessionList.value.length > 0 && selectedSids.value.length === sessionList.value.length
)

const toggleSelect = (sid) => {
  const i = selectedSids.value.indexOf(sid)
  if (i >= 0) {
    selectedSids.value.splice(i, 1)
  } else {
    selectedSids.value.push(sid)
  }
}

const toggleSelectAll = () => {
  selectedSids.value = allSelected.value
    ? []
    : sessionList.value.map((s) => s.sessionId)
}

// 删除后的收尾：刷新列表、修正当前选中会话
const afterDelete = async (deletedSids) => {
  selectedSids.value = selectedSids.value.filter((s) => !deletedSids.includes(s))
  if (deletedSids.includes(currentSid.value)) {
    closeSSE()
    loading.value = false
    currentSid.value = ''
    msgList.value = []
  }
  await fetchSessionList()
  if (!currentSid.value) {
    if (sessionList.value.length > 0) {
      await switchSession(sessionList.value[0].sessionId)
    } else {
      await handleNewSession()
    }
  }
}

// 删除单个会话
const deleteSession = async (sid) => {
  if (!confirm('确定删除该对话吗？')) return
  try {
    await fetch(`${baseUrl}/session/delete/${sid}`, { method: 'DELETE' })
  } catch (e) {
    console.error('删除会话失败：', e)
  }
  await afterDelete([sid])
}

// 批量删除选中的会话
const batchDelete = async () => {
  if (selectedSids.value.length === 0) return
  if (!confirm(`确定删除选中的 ${selectedSids.value.length} 个对话吗？`)) return
  const ids = [...selectedSids.value]
  try {
    await Promise.all(
      ids.map((sid) => fetch(`${baseUrl}/session/delete/${sid}`, { method: 'DELETE' }))
    )
  } catch (e) {
    console.error('批量删除失败：', e)
  }
  await afterDelete(ids)
}

// 关闭 SSE
const closeSSE = () => {
  if (eventSource) {
    eventSource.close()
    eventSource = null
  }
}

// 发送消息 + SSE 流式接收（后端负责多轮记忆与落库）
const sendMsg = async () => {
  const text = inputText.value.trim()
  if (!text || loading.value || !currentSid.value) return
  inputText.value = ''

  // 先在本地展示用户消息
  msgList.value.push({ role: 'user', content: text })
  // AI 占位气泡
  const aiMsg = { role: 'assistant', content: '' }
  msgList.value.push(aiMsg)
  loading.value = true
  scrollBottom()

  const url = `${baseUrl}/chat/stream?sessionId=${encodeURIComponent(currentSid.value)}&query=${encodeURIComponent(text)}`
  eventSource = new EventSource(url)

  eventSource.onmessage = (e) => {
    if (e.data === '[DONE]') {
      closeSSE()
      loading.value = false
      fetchSessionList() // 刷新标题与排序
      scrollBottom()
      return
    }
    try {
      aiMsg.content += JSON.parse(e.data)
    } catch {
      aiMsg.content += e.data
    }
    scrollBottom()
  }

  eventSource.onerror = () => {
    closeSSE()
    loading.value = false
    // 若流中断且没有任何回答，给出提示
    if (!aiMsg.content) {
      aiMsg.content = '（连接中断，请重试）'
    }
  }
}

onMounted(async () => {
  await fetchSessionList()
  if (sessionList.value.length > 0) {
    await switchSession(sessionList.value[0].sessionId)
  } else {
    await handleNewSession()
  }
})
</script>

<style scoped>
.chat-container {
  display: flex;
  height: 90vh;
  gap: 8px;
}
.sidebar {
  width: 240px;
  border-right: 1px solid #eee;
  padding: 12px;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}
.new-chat-btn {
  width: 100%;
  padding: 10px;
  background: #2b77e7;
  color: white;
  border: none;
  border-radius: 6px;
  cursor: pointer;
  font-size: 16px;
  margin-bottom: 8px;
}
.session-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 2px 6px 8px;
  font-size: 13px;
}
.select-all {
  display: flex;
  align-items: center;
  gap: 5px;
  cursor: pointer;
  color: #555;
  user-select: none;
}
.batch-del {
  border: none;
  background: #fee2e2;
  color: #dc2626;
  padding: 4px 10px;
  border-radius: 4px;
  cursor: pointer;
  font-size: 13px;
}
.batch-del:hover {
  background: #fecaca;
}
.session-list {
  flex: 1;
  overflow-y: auto;
}
.session-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 10px;
  border-radius: 4px;
  cursor: pointer;
  margin-bottom: 4px;
  font-size: 14px;
}
.session-item:hover {
  background: #f1f5ff;
}
.session-item.active {
  background: #dbeafe;
}
.session-check {
  width: 16px;
  height: 16px;
  border: 1.5px solid #cbd5e1;
  border-radius: 4px;
  background: #fff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}
.session-check.checked {
  background: #ecfdf5;
  border-color: #16a34a;
}
.session-check.checked::after {
  content: '✓';
  color: #16a34a;
  font-size: 12px;
  font-weight: 700;
  line-height: 1;
}
.session-title {
  flex: 1;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.session-del {
  border: none;
  background: transparent;
  color: #999;
  font-size: 16px;
  cursor: pointer;
  padding: 0 4px;
  line-height: 1;
  visibility: hidden;
}
.session-item:hover .session-del {
  visibility: visible;
}
.session-del:hover {
  color: #dc2626;
}
.empty-tip {
  color: #999;
  font-size: 13px;
  text-align: center;
  margin-top: 20px;
}
.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.msg-box {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
}
.msg-item {
  margin: 10px 0;
  display: flex;
}
.msg-item.user {
  justify-content: flex-end;
}
.msg-item.assistant {
  justify-content: flex-start;
}
.msg-bubble {
  max-width: 70%;
  padding: 10px 14px;
  border-radius: 12px;
  white-space: pre-wrap;
  word-break: break-word;
}
.user .msg-bubble {
  background: #2b77e7;
  color: white;
}
.assistant .msg-bubble {
  background: #f3f4f6;
  color: #222;
}
.loading {
  color: #666;
}
.input-area {
  display: flex;
  gap: 8px;
  padding: 12px;
  border-top: 1px solid #eee;
}
.input-area input {
  flex: 1;
  padding: 10px 12px;
  border: 1px solid #ddd;
  border-radius: 6px;
  outline: none;
}
.input-area button {
  padding: 0 18px;
  background: #2b77e7;
  color: white;
  border: none;
  border-radius: 6px;
  cursor: pointer;
}
button:disabled {
  background: #94b8f0;
  cursor: not-allowed;
}
</style>
