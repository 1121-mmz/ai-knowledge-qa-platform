<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  Bot,
  Check,
  ChevronRight,
  Copy,
  FileText,
  Link2,
  LoaderCircle,
  MessageSquarePlus,
  PanelLeftOpen,
  Plus,
  SendHorizontal,
  Sparkles,
  ThumbsDown,
  ThumbsUp,
  Trash2,
  UserRound,
  X
} from '@lucide/vue'
import { api } from '../api/client'
import { useAuthStore } from '../stores/auth'
import { pushToast } from '../composables/useToast'
import { relativeTime } from '../utils/format'
import EmptyState from '../components/EmptyState.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const sessions = ref([])
const knowledgeBases = ref([])
const activeSessionId = ref('')
const selectedKbId = ref('')
const messages = ref([])
const query = ref('')
const loading = ref(false)
const sessionsLoading = ref(true)
const messagesLoading = ref(false)
const mobileSessionsOpen = ref(false)
const feedbackState = ref({})
const copiedMessageId = ref('')
const scrollArea = ref(null)

const activeSession = computed(() =>
  sessions.value.find((session) => String(session.sessionId) === String(activeSessionId.value))
)
const activeKb = computed(() =>
  knowledgeBases.value.find((kb) => String(kb.kbId) === String(activeSession.value?.kbId))
)
const title = computed(() => activeSession.value?.title || '新对话')
const canSend = computed(() => query.value.trim() && !loading.value)

const starters = [
  '这个项目的主流程是什么？',
  '知识库文档需要经过哪些审核状态？',
  '没有检索到依据时，系统会如何处理？'
]

async function loadInitial() {
  sessionsLoading.value = true
  try {
    const [kbList, sessionList] = await Promise.all([api.listKnowledgeBases(), api.listSessions()])
    knowledgeBases.value = kbList || []
    sessions.value = sessionList || []
    selectedKbId.value =
      String(route.query.kbId || knowledgeBases.value[0]?.kbId || '') || ''

    const targetSession = sessions.value.find(
      (session) => String(session.sessionId) === String(route.query.sessionId)
    )
    if (targetSession) {
      await selectSession(targetSession.sessionId)
    } else if (sessions.value.length) {
      await selectSession(sessions.value[0].sessionId)
    }

    if (route.query.prompt) {
      await sendQuestion(String(route.query.prompt))
      router.replace({ name: 'chat', query: { sessionId: activeSessionId.value } })
    }
  } finally {
    sessionsLoading.value = false
  }
}

async function createSession(kbId = selectedKbId.value) {
  if (!kbId) {
    pushToast('请先选择知识库', 'warning')
    return null
  }
  const session = await api.createSession({
    kbId: Number(kbId),
    title: '新对话'
  })
  sessions.value.unshift(session)
  activeSessionId.value = session.sessionId
  messages.value = []
  mobileSessionsOpen.value = false
  return session
}

async function selectSession(sessionId) {
  activeSessionId.value = sessionId
  messagesLoading.value = true
  mobileSessionsOpen.value = false
  try {
    const result = await api.getMessages(sessionId)
    messages.value = (result || []).map((message) => ({
      ...message,
      citations: []
    }))
    scrollToBottom()
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    messagesLoading.value = false
  }
}

async function sendQuestion(text = query.value) {
  const trimmed = text.trim()
  if (!trimmed || loading.value) return
  if (!activeSessionId.value) {
    const created = await createSession()
    if (!created) return
  }
  query.value = ''
  loading.value = true
  const userTemp = {
    messageId: `temp-user-${Date.now()}`,
    role: 'user',
    content: trimmed,
    createdAt: new Date().toISOString()
  }
  const assistantTemp = {
    messageId: `temp-assistant-${Date.now()}`,
    role: 'assistant',
    content: '',
    pending: true,
    citations: [],
    createdAt: new Date().toISOString()
  }
  messages.value.push(userTemp, assistantTemp)
  scrollToBottom()

  try {
    const result = await api.ask({
      sessionId: activeSessionId.value,
      query: trimmed
    })
    userTemp.messageId = result.userMessageId
    Object.assign(assistantTemp, {
      messageId: result.assistantMessageId,
      content: result.answer,
      pending: false,
      grounded: result.grounded,
      citations: result.citations || [],
      manualTicketId: result.manualTicketId,
      latencyMs: result.latencyMs
    })
    const list = await api.listSessions()
    sessions.value = list || sessions.value
    scrollToBottom()
  } catch (error) {
    messages.value = messages.value.filter(
      (message) => message !== userTemp && message !== assistantTemp
    )
    pushToast(error.message, 'error')
  } finally {
    loading.value = false
  }
}

async function removeSession(session) {
  if (!window.confirm(`确定删除会话“${session.title || '新对话'}”吗？`)) return
  try {
    await api.deleteSession(session.sessionId)
    sessions.value = sessions.value.filter(
      (item) => String(item.sessionId) !== String(session.sessionId)
    )
    if (String(activeSessionId.value) === String(session.sessionId)) {
      activeSessionId.value = ''
      messages.value = []
      if (sessions.value.length) await selectSession(sessions.value[0].sessionId)
    }
    pushToast('会话已删除', 'success')
  } catch (error) {
    pushToast(error.message, 'error')
  }
}

async function sendFeedback(message, rating) {
  if (!message.messageId || String(message.messageId).startsWith('temp-')) return
  try {
    await api.sendFeedback({
      messageId: message.messageId,
      rating,
      comment: ''
    })
    feedbackState.value[message.messageId] = rating
    pushToast('反馈已记录', 'success', 2400)
  } catch (error) {
    pushToast(error.message, 'error')
  }
}

async function copyAnswer(message) {
  try {
    await navigator.clipboard.writeText(message.content)
    copiedMessageId.value = message.messageId
    window.setTimeout(() => {
      copiedMessageId.value = ''
    }, 1600)
  } catch {
    pushToast('复制失败，请手动选择文本', 'warning')
  }
}

function scrollToBottom() {
  nextTick(() => {
    if (scrollArea.value) scrollArea.value.scrollTop = scrollArea.value.scrollHeight
  })
}

function newSession() {
  createSession().catch((error) => pushToast(error.message, 'error'))
}

watch(mobileSessionsOpen, (open) => {
  document.body.classList.toggle('no-scroll', open)
})

onMounted(loadInitial)
</script>

<template>
  <section class="chat-page" aria-labelledby="chat-title">
    <div class="chat-shell">
      <aside class="session-panel" :class="{ 'is-open': mobileSessionsOpen }" aria-label="问答会话">
        <div class="session-panel__head">
          <div>
            <span class="eyebrow">历史会话</span>
            <h2>知识对话</h2>
          </div>
          <button class="icon-button session-panel__close" type="button" aria-label="关闭会话栏" @click="mobileSessionsOpen = false">
            <X :size="18" />
          </button>
        </div>

        <button class="btn btn--primary btn--wide" type="button" @click="newSession">
          <Plus :size="16" />
          新建对话
        </button>

        <div class="session-panel__list">
          <div v-if="sessionsLoading" class="session-skeleton">
            <div class="loading-line"></div>
            <span class="muted">正在读取会话</span>
          </div>
          <template v-else-if="sessions.length">
            <button
              v-for="session in sessions"
              :key="session.sessionId"
              class="session-row"
              :class="{ active: String(activeSessionId) === String(session.sessionId) }"
              type="button"
              @click="selectSession(session.sessionId)"
            >
              <span class="session-row__main">
                <strong>{{ session.title || '新对话' }}</strong>
                <small>{{ relativeTime(session.lastActive) }}</small>
              </span>
              <span class="session-row__delete" role="button" tabindex="0" aria-label="删除会话" @click.stop="removeSession(session)" @keydown.enter.stop="removeSession(session)">
                <Trash2 :size="14" />
              </span>
            </button>
          </template>
          <p v-else class="session-panel__empty">还没有历史会话</p>
        </div>

        <div class="session-panel__kb">
          <label class="field">
            <span>新会话知识库</span>
            <select v-model="selectedKbId" class="select">
              <option v-for="kb in knowledgeBases" :key="kb.kbId" :value="kb.kbId">
                {{ kb.kbName }}
              </option>
            </select>
          </label>
        </div>
      </aside>

      <div v-if="mobileSessionsOpen" class="session-backdrop" @click="mobileSessionsOpen = false"></div>

      <section class="conversation" aria-label="问答内容">
        <header class="conversation__head">
          <div class="conversation__title">
            <button class="icon-button conversation__menu" type="button" aria-label="打开会话栏" @click="mobileSessionsOpen = true">
              <PanelLeftOpen :size="18" />
            </button>
            <span class="conversation__mark" aria-hidden="true"><Sparkles :size="18" /></span>
            <div>
              <h1 id="chat-title">{{ title }}</h1>
              <p>
                <span v-if="activeKb">{{ activeKb.kbName }}</span>
                <span v-else>选择知识库后开始提问</span>
                <span>·</span>
                <span>{{ messages.length }} 条消息</span>
              </p>
            </div>
          </div>
          <button class="btn btn--secondary btn--compact" type="button" @click="newSession">
            <MessageSquarePlus :size="15" />
            新对话
          </button>
        </header>

        <div ref="scrollArea" class="message-scroll">
          <div v-if="messagesLoading" class="conversation-loading">
            <div class="loading-line"></div>
            <span class="muted">正在加载历史消息</span>
          </div>
          <div v-else-if="!messages.length" class="conversation-empty">
            <span class="conversation-empty__mark" aria-hidden="true"><Bot :size="26" /></span>
            <h2>{{ activeSessionId ? '从一个问题开始' : '从知识库得到有出处的回答' }}</h2>
            <p>
              系统只检索已发布文档，返回 Top-3 相关分块。没有可支撑内容时会拒答，并生成转人工记录。
            </p>
            <div class="starter-list">
              <button
                v-for="starter in starters"
                :key="starter"
                type="button"
                @click="sendQuestion(starter)"
              >
                <span>{{ starter }}</span>
                <ChevronRight :size="14" />
              </button>
            </div>
          </div>

          <template v-else>
            <article
              v-for="message in messages"
              :key="message.messageId"
              class="message"
              :class="`message--${message.role}`"
            >
              <div class="message__avatar" aria-hidden="true">
                <UserRound v-if="message.role === 'user'" :size="17" />
                <Bot v-else :size="17" />
              </div>
              <div class="message__body">
                <div class="message__meta">
                  <strong>{{ message.role === 'user' ? auth.displayName : '知识库助手' }}</strong>
                  <span>{{ relativeTime(message.createdAt) }}</span>
                  <span v-if="message.latencyMs" class="mono">{{ message.latencyMs }}ms</span>
                </div>

                <div v-if="message.pending" class="answer-pending" role="status">
                  <LoaderCircle class="spin" :size="16" />
                  <span>正在检索已发布文档并准备引用</span>
                </div>

                <template v-else>
                  <p class="message__content">{{ message.content }}</p>

                  <div v-if="message.role === 'assistant'" class="message__tools">
                    <button
                      type="button"
                      :aria-label="copiedMessageId === message.messageId ? '已复制' : '复制回答'"
                      @click="copyAnswer(message)"
                    >
                      <Check v-if="copiedMessageId === message.messageId" :size="14" />
                      <Copy v-else :size="14" />
                      {{ copiedMessageId === message.messageId ? '已复制' : '复制' }}
                    </button>
                    <button
                      type="button"
                      :class="{ active: feedbackState[message.messageId] === 5 }"
                      aria-label="回答有帮助"
                      @click="sendFeedback(message, 5)"
                    >
                      <ThumbsUp :size="14" />
                    </button>
                    <button
                      type="button"
                      :class="{ active: feedbackState[message.messageId] === 1 }"
                      aria-label="回答没有帮助"
                      @click="sendFeedback(message, 1)"
                    >
                      <ThumbsDown :size="14" />
                    </button>
                  </div>

                  <div v-if="message.citations?.length" class="citation-list">
                    <span class="citation-list__label"><Link2 :size="13" /> 引用来源</span>
                    <div
                      v-for="citation in message.citations"
                      :key="`${message.messageId}-${citation.docId}-${citation.source}`"
                      class="citation-card"
                    >
                      <FileText :size="15" aria-hidden="true" />
                      <div>
                        <strong>{{ citation.title || citation.source || '知识库文档' }}</strong>
                        <p>{{ citation.snippet }}</p>
                      </div>
                    </div>
                  </div>

                  <div v-else-if="message.grounded === false" class="refusal-note">
                    <strong>未找到可支撑回答的内容</strong>
                    <span v-if="message.manualTicketId">已生成转人工记录 #{{ message.manualTicketId }}</span>
                    <span v-else>建议换一种问法，或联系知识库管理员补充文档。</span>
                  </div>

                  <span v-else-if="message.refDocIds" class="citation-count">
                    <Link2 :size="13" />
                    该回答引用了 {{ String(message.refDocIds).split(',').length }} 篇文档
                  </span>
                </template>
              </div>
            </article>
          </template>
        </div>

        <form class="composer" @submit.prevent="sendQuestion()">
          <div class="composer__field">
            <label class="sr-only" for="chat-query">输入问题</label>
            <textarea
              id="chat-query"
              v-model="query"
              class="textarea composer__input"
              rows="1"
              placeholder="输入问题，按 Enter 发送"
              @keydown.enter.exact.prevent="sendQuestion()"
            ></textarea>
            <button class="btn btn--primary composer__send" type="submit" :disabled="!canSend">
              <LoaderCircle v-if="loading" class="spin" :size="17" />
              <SendHorizontal v-else :size="17" />
              <span>{{ loading ? '检索中' : '发送' }}</span>
            </button>
          </div>
          <div class="composer__meta">
            <span>回答仅基于当前知识库中已发布的内容</span>
            <span class="mono">Top-3 retrieval</span>
          </div>
        </form>
      </section>
    </div>
  </section>
</template>

<style scoped>
.chat-page {
  min-height: 0;
}

.chat-shell {
  display: grid;
  height: clamp(640px, calc(100svh - var(--topbar-height) - 88px), 920px);
  min-height: 0;
  grid-template-columns: 260px minmax(0, 1fr);
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--surface);
}

.session-panel {
  display: flex;
  min-height: 0;
  flex-direction: column;
  gap: 14px;
  border-right: 1px solid var(--line);
  background: #222221;
  padding: 16px;
}

.session-panel__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.session-panel__head h2 {
  margin-top: 3px;
  font-size: 17px;
}

.session-panel__close {
  display: none;
}

.session-panel__list {
  min-height: 0;
  flex: 1;
  overflow-y: auto;
}

.session-skeleton {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 10px 0;
}

.session-row {
  display: flex;
  width: 100%;
  min-height: 50px;
  align-items: center;
  gap: 8px;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: transparent;
  padding: 8px 9px;
  color: var(--muted-strong);
  text-align: left;
  cursor: pointer;
  transition: background 150ms var(--ease), border-color 150ms var(--ease), color 150ms var(--ease);
}

.session-row:hover {
  background: rgba(255, 255, 255, 0.03);
  color: var(--ink);
}

.session-row.active {
  border-color: rgba(143, 166, 142, 0.2);
  background: var(--sage-soft);
  color: var(--ink);
}

.session-row__main {
  min-width: 0;
  flex: 1;
}

.session-row__main strong,
.session-row__main small {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-row__main strong {
  font-size: 12px;
  font-weight: 500;
}

.session-row__main small {
  margin-top: 3px;
  color: var(--muted);
  font-size: 10px;
}

.session-row__delete {
  display: grid;
  width: 26px;
  height: 26px;
  flex: 0 0 26px;
  place-items: center;
  border-radius: 4px;
  color: var(--muted);
  opacity: 0;
  cursor: pointer;
}

.session-row:hover .session-row__delete,
.session-row:focus-within .session-row__delete {
  opacity: 1;
}

.session-row__delete:hover {
  background: var(--danger-soft);
  color: var(--danger);
}

.session-panel__empty {
  padding: 24px 8px;
  color: var(--muted);
  font-size: 11px;
  text-align: center;
}

.session-panel__kb {
  border-top: 1px solid var(--line);
  padding-top: 14px;
}

.session-panel__kb .select {
  min-height: 38px;
}

.conversation {
  display: grid;
  min-width: 0;
  min-height: 0;
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.conversation__head {
  display: flex;
  min-height: 72px;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid var(--line);
  padding: 0 20px;
}

.conversation__title {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 11px;
}

.conversation__mark {
  display: grid;
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  color: var(--sage-bright);
}

.conversation__title > div {
  min-width: 0;
}

.conversation__title h1 {
  overflow: hidden;
  font-size: 17px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.conversation__title p {
  display: flex;
  gap: 5px;
  margin-top: 2px;
  color: var(--muted);
  font-size: 10px;
}

.conversation__menu {
  display: none;
}

.message-scroll {
  min-height: 0;
  overflow-y: auto;
  padding: 24px 28px;
  scroll-behavior: smooth;
}

.conversation-loading {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 30px 0;
}

.conversation-empty {
  display: flex;
  width: min(100%, 600px);
  min-height: 100%;
  margin: 0 auto;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 24px 0;
  text-align: center;
}

.conversation-empty__mark {
  display: grid;
  width: 54px;
  height: 54px;
  place-items: center;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  background: var(--surface-raised);
  color: var(--sage-bright);
}

.conversation-empty h2 {
  margin-top: 18px;
  font-size: 24px;
}

.conversation-empty p {
  max-width: 510px;
  margin-top: 9px;
  color: var(--muted);
  line-height: 1.7;
}

.starter-list {
  display: grid;
  width: 100%;
  grid-template-columns: 1fr;
  gap: 8px;
  margin-top: 24px;
}

.starter-list button {
  display: flex;
  min-height: 44px;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: transparent;
  padding: 0 13px;
  color: var(--muted-strong);
  text-align: left;
  cursor: pointer;
  transition: background 150ms var(--ease), border-color 150ms var(--ease), color 150ms var(--ease);
}

.starter-list button:hover {
  border-color: var(--line-strong);
  background: var(--surface-raised);
  color: var(--ink);
}

.message {
  display: flex;
  gap: 12px;
  margin-bottom: 26px;
}

.message--user {
  flex-direction: row-reverse;
}

.message__avatar {
  display: grid;
  width: 32px;
  height: 32px;
  flex: 0 0 32px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  color: var(--muted-strong);
}

.message--assistant .message__avatar {
  background: var(--sage-soft);
  color: var(--sage-bright);
}

.message__body {
  width: min(100%, 760px);
}

.message--user .message__body {
  width: min(82%, 620px);
}

.message__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  color: var(--muted);
  font-size: 10px;
}

.message--user .message__meta {
  justify-content: flex-end;
}

.message__meta strong {
  color: var(--ink-soft);
  font-size: 11px;
  font-weight: 500;
}

.message__content {
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: #222221;
  padding: 14px 16px;
  color: var(--ink-soft);
  font-size: 14px;
  line-height: 1.75;
  white-space: pre-wrap;
}

.message--user .message__content {
  border-color: rgba(143, 166, 142, 0.2);
  background: var(--sage-soft);
  color: var(--ink);
}

.answer-pending {
  display: flex;
  align-items: center;
  gap: 8px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: #222221;
  padding: 13px 15px;
  color: var(--muted);
  font-size: 12px;
}

.message__tools {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 7px;
}

.message__tools button {
  display: inline-flex;
  min-height: 28px;
  align-items: center;
  gap: 4px;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: transparent;
  padding: 0 7px;
  color: var(--muted);
  font-size: 10px;
  cursor: pointer;
}

.message__tools button:hover,
.message__tools button.active {
  border-color: var(--line);
  background: var(--surface-raised);
  color: var(--ink-soft);
}

.citation-list {
  display: flex;
  flex-direction: column;
  gap: 7px;
  margin-top: 12px;
}

.citation-list__label,
.citation-count {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--muted);
  font-size: 10px;
}

.citation-card {
  display: flex;
  gap: 9px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  padding: 10px 11px;
  color: var(--muted);
}

.citation-card > svg {
  margin-top: 2px;
  flex: 0 0 auto;
  color: var(--sage-bright);
}

.citation-card strong {
  display: block;
  color: var(--ink-soft);
  font-size: 11px;
  font-weight: 500;
}

.citation-card p {
  margin-top: 3px;
  font-size: 10px;
  line-height: 1.55;
}

.refusal-note {
  display: flex;
  flex-direction: column;
  gap: 3px;
  margin-top: 10px;
  border: 1px solid rgba(207, 155, 110, 0.22);
  border-radius: var(--radius-sm);
  background: var(--amber-soft);
  padding: 10px 11px;
  color: #d9ad87;
  font-size: 11px;
}

.refusal-note strong {
  font-weight: 500;
}

.composer {
  border-top: 1px solid var(--line);
  background: var(--surface);
  padding: 12px 16px 10px;
}

.composer__field {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  background: #20201f;
  padding: 6px;
  transition: border-color 140ms var(--ease), box-shadow 140ms var(--ease);
}

.composer__field:focus-within {
  border-color: var(--sage);
  box-shadow: 0 0 0 3px rgba(143, 166, 142, 0.1);
}

.composer__input {
  min-height: 38px;
  max-height: 130px;
  border: 0;
  background: transparent;
  padding: 8px 9px;
  box-shadow: none;
}

.composer__input:focus {
  border: 0;
  background: transparent;
  box-shadow: none;
}

.composer__send {
  min-height: 38px;
  flex: 0 0 auto;
}

.composer__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 7px 4px 0;
  color: var(--muted);
  font-size: 9px;
}

.session-backdrop {
  display: none;
}

.spin {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 980px) {
  .chat-shell {
    grid-template-columns: 230px minmax(0, 1fr);
  }
}

@media (max-width: 820px) {
  .chat-shell {
    height: calc(100svh - var(--topbar-height) - 44px);
    grid-template-columns: 1fr;
  }

  .session-panel {
    position: fixed;
    inset: 0 auto 0 0;
    z-index: 80;
    width: min(300px, calc(100vw - 48px));
    transform: translateX(-104%);
    transition: transform 200ms var(--ease);
  }

  .session-panel.is-open {
    transform: translateX(0);
  }

  .session-panel__close,
  .conversation__menu {
    display: inline-grid;
  }

  .session-backdrop {
    position: fixed;
    inset: 0;
    z-index: 70;
    display: block;
    background: rgba(0, 0, 0, 0.56);
  }

  .message-scroll {
    padding: 18px 16px;
  }
}

@media (max-width: 560px) {
  .conversation__head {
    padding: 0 12px;
  }

  .conversation__head > .btn {
    display: none;
  }

  .conversation__title p span:nth-child(n + 3) {
    display: none;
  }

  .message--user .message__body {
    width: min(90%, 620px);
  }

  .message__avatar {
    display: none;
  }

  .composer__send span {
    display: none;
  }

  .composer__send {
    width: 40px;
    padding: 0;
  }

  .composer__meta span:last-child {
    display: none;
  }
}
</style>
