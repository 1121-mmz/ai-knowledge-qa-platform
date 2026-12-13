<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import {
  ArrowRight,
  BookOpen,
  CheckCircle2,
  ChevronRight,
  Clock3,
  FileText,
  LibraryBig,
  MessageSquareText,
  SendHorizontal,
  Sparkles,
  UploadCloud
} from '@lucide/vue'
import { api } from '../api/client'
import { useAuthStore } from '../stores/auth'
import { formatDate, formatNumber, formatPercent, relativeTime } from '../utils/format'
import MetricCard from '../components/MetricCard.vue'
import PageHeader from '../components/PageHeader.vue'
import StatusPill from '../components/StatusPill.vue'
import EmptyState from '../components/EmptyState.vue'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(true)
const stats = ref(null)
const documents = ref([])
const sessions = ref([])
const knowledgeBases = ref([])
const selectedKbId = ref('')
const prompt = ref('')

const suggestions = [
  '项目主流程包含哪些步骤？',
  '文档如何进入待审核状态？',
  '知识库没有依据时怎么处理？'
]

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '上午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const metricCards = computed(() => {
  if (auth.canManage && stats.value) {
    return [
      {
        label: '文档总量',
        value: formatNumber(stats.value.documentCount),
        hint: `${formatNumber(stats.value.publishedDocumentCount)} 篇已发布`,
        icon: LibraryBig
      },
      {
        label: '待审核',
        value: formatNumber(stats.value.pendingReviewCount),
        hint: '进入审核中心处理',
        icon: CheckCircle2,
        tone: 'amber'
      },
      {
        label: '今日提问',
        value: formatNumber(stats.value.asksToday),
        hint: `${formatNumber(stats.value.refusalsToday)} 次拒答`,
        icon: MessageSquareText
      },
      {
        label: '回答命中率',
        value: formatPercent(stats.value.hitRate),
        hint: '按今日 ASK / REFUSAL 统计',
        icon: Sparkles,
        tone: 'sage'
      }
    ]
  }
  return [
    {
      label: '可访问文档',
      value: formatNumber(documents.value.length),
      hint: '当前已发布内容',
      icon: LibraryBig
    },
    {
      label: '我的会话',
      value: formatNumber(sessions.value.length),
      hint: '可继续历史问答',
      icon: MessageSquareText
    },
    {
      label: '检索范围',
      value: 'Top-3',
      hint: '按知识库召回分块',
      icon: BookOpen
    },
    {
      label: '拒答策略',
      value: '可追溯',
      hint: '无依据转人工记录',
      icon: CheckCircle2,
      tone: 'sage'
    }
  ]
})

async function loadDashboard() {
  loading.value = true
  try {
    const baseRequests = [
      api.listKnowledgeBases(),
      api.listDocuments({ page: 1, size: 5 }),
      api.listSessions()
    ]
    if (auth.canManage) baseRequests.push(api.statsOverview())
    const [kbResult, docsResult, sessionsResult, statsResult] = await Promise.all(baseRequests)
    knowledgeBases.value = kbResult || []
    selectedKbId.value = knowledgeBases.value[0]?.kbId || ''
    documents.value = docsResult?.records || []
    sessions.value = sessionsResult || []
    stats.value = statsResult || null
  } finally {
    loading.value = false
  }
}

function startQuestion(text = prompt.value) {
  const question = text.trim()
  if (!question) return
  router.push({
    name: 'chat',
    query: {
      prompt: question,
      kbId: selectedKbId.value || undefined
    }
  })
}

function openFilePicker() {}

onMounted(loadDashboard)
</script>

<template>
  <div class="dashboard-page">
    <PageHeader
      eyebrow="Knowledge workspace"
      :title="`${greeting}，${auth.displayName}`"
      description="从已发布文档开始检索，查看审核进度与团队知识库运行情况。"
    >
      <template #actions>
        <RouterLink to="/documents/upload" v-if="auth.canManage" class="btn btn--secondary">
          <UploadCloud :size="16" />
          上传文档
        </RouterLink>
        <button class="btn btn--primary" type="button" @click="startQuestion()">
          <MessageSquareText :size="16" />
          发起提问
        </button>
      </template>
    </PageHeader>

    <div v-if="loading" class="surface surface--padded dashboard-loading">
      <div class="loading-line"></div>
      <span class="muted">正在读取知识库状态</span>
    </div>

    <template v-else>
      <section class="workspace-grid" aria-label="工作台概览">
        <article class="ask-panel">
          <div class="ask-panel__head">
            <span class="ask-panel__icon" aria-hidden="true"><Sparkles :size="18" /></span>
            <div>
              <h2>从知识库开始一次检索</h2>
              <p>答案只来自当前知识库中已发布的文档。</p>
            </div>
          </div>

          <form class="ask-panel__form" @submit.prevent="startQuestion()">
            <label class="sr-only" for="dashboard-question">输入问题</label>
            <textarea
              id="dashboard-question"
              v-model="prompt"
              class="textarea ask-panel__input"
              placeholder="例如：项目主流程包含哪些步骤？"
              @keydown.enter.exact.prevent="startQuestion()"
            ></textarea>
            <div class="ask-panel__controls">
              <label class="ask-panel__select">
                <span class="sr-only">选择知识库</span>
                <select v-model="selectedKbId" class="select">
                  <option v-for="kb in knowledgeBases" :key="kb.kbId" :value="kb.kbId">
                    {{ kb.kbName }}
                  </option>
                </select>
              </label>
              <button class="btn btn--primary" type="submit" :disabled="!prompt.trim()">
                开始检索
                <SendHorizontal :size="16" />
              </button>
            </div>
          </form>

          <div class="ask-panel__suggestions">
            <span class="muted">可以这样问</span>
            <button
              v-for="suggestion in suggestions"
              :key="suggestion"
              type="button"
              @click="startQuestion(suggestion)"
            >
              {{ suggestion }}
              <ArrowRight :size="13" />
            </button>
          </div>
        </article>

        <article class="workflow-panel surface">
          <div class="workflow-panel__head">
            <div>
              <span class="eyebrow">发布链路</span>
              <h2>文档进入问答前的四道检查</h2>
            </div>
            <span class="mono workflow-panel__index">01—04</span>
          </div>
          <ol class="workflow-list">
            <li>
              <span>01</span>
              <div><strong>上传并解析</strong><small>PDF、TXT、Markdown 统一分块</small></div>
            </li>
            <li>
              <span>02</span>
              <div><strong>等待审核</strong><small>状态机和操作日志同时落库</small></div>
            </li>
            <li>
              <span>03</span>
              <div><strong>审核发布</strong><small>仅已发布内容进入 ChromaDB</small></div>
            </li>
            <li>
              <span>04</span>
              <div><strong>带引用回答</strong><small>无依据时拒答并生成转人工记录</small></div>
            </li>
          </ol>
        </article>
      </section>

      <section class="metric-grid" aria-label="关键指标">
        <MetricCard
          v-for="metric in metricCards"
          :key="metric.label"
          :label="metric.label"
          :value="metric.value"
          :hint="metric.hint"
          :tone="metric.tone"
        >
          <template #icon>
            <component :is="metric.icon" :size="18" />
          </template>
        </MetricCard>
      </section>

      <section class="dashboard-bottom">
        <article class="surface recent-documents">
          <div class="section-head">
            <div>
              <h2>最近文档</h2>
              <p>按更新时间展示当前可访问的知识内容</p>
            </div>
            <RouterLink to="/documents" class="text-link">
              查看文档库
              <ChevronRight :size="14" />
            </RouterLink>
          </div>

          <div v-if="documents.length" class="recent-doc-list">
            <RouterLink
              v-for="doc in documents"
              :key="doc.docId"
              :to="{ name: 'documents', query: { focus: doc.docId } }"
              class="recent-doc"
            >
              <span class="recent-doc__icon" aria-hidden="true"><FileText :size="17" /></span>
              <span class="recent-doc__copy">
                <strong>{{ doc.title }}</strong>
                <small>{{ doc.kbName }} · {{ doc.chunkCount }} 个分块</small>
              </span>
              <StatusPill :status="doc.status" />
              <time class="recent-doc__time">{{ relativeTime(doc.updatedAt || doc.createdAt) }}</time>
            </RouterLink>
          </div>
          <EmptyState
            v-else
            title="还没有可访问文档"
            description="知识库管理员上传并发布文档后，这里会显示最近内容。"
          >
            <RouterLink v-if="auth.canManage" to="/documents/upload" class="btn btn--primary btn--compact">
              上传第一篇文档
            </RouterLink>
          </EmptyState>
        </article>

        <article class="surface recent-sessions">
          <div class="section-head">
            <div>
              <h2>最近会话</h2>
              <p>继续此前的知识检索</p>
            </div>
            <RouterLink to="/chat" class="text-link">
              全部会话
              <ChevronRight :size="14" />
            </RouterLink>
          </div>
          <div v-if="sessions.length" class="session-mini-list">
            <RouterLink
              v-for="session in sessions.slice(0, 4)"
              :key="session.sessionId"
              :to="{ name: 'chat', query: { sessionId: session.sessionId } }"
              class="session-mini"
            >
              <span class="session-mini__icon" aria-hidden="true"><Clock3 :size="16" /></span>
              <span>
                <strong>{{ session.title || '新对话' }}</strong>
                <small>{{ relativeTime(session.lastActive) }}</small>
              </span>
              <ChevronRight :size="14" />
            </RouterLink>
          </div>
          <EmptyState
            v-else
            title="还没有会话"
            description="提一个问题，系统会保留上下文与引用。"
          >
            <RouterLink to="/chat" class="btn btn--secondary btn--compact">创建会话</RouterLink>
          </EmptyState>
        </article>
      </section>
    </template>
  </div>
</template>

<style scoped>
.dashboard-loading {
  display: flex;
  min-height: 180px;
  flex-direction: column;
  justify-content: center;
  gap: 14px;
}

.workspace-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(300px, 0.75fr);
  gap: 16px;
}

.ask-panel,
.workflow-panel {
  min-height: 318px;
}

.ask-panel {
  display: flex;
  flex-direction: column;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--surface);
  padding: 22px;
}

.ask-panel__head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.ask-panel__icon {
  display: grid;
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  place-items: center;
  border: 1px solid rgba(143, 166, 142, 0.22);
  border-radius: var(--radius-sm);
  background: var(--sage-soft);
  color: var(--sage-bright);
}

.ask-panel h2 {
  font-size: 18px;
}

.ask-panel__head p {
  margin-top: 4px;
  color: var(--muted);
  font-size: 12px;
}

.ask-panel__form {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 12px;
  margin-top: 20px;
}

.ask-panel__input {
  min-height: 96px;
  flex: 1;
  background: #20201f;
}

.ask-panel__controls {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ask-panel__select {
  min-width: 210px;
  flex: 1;
}

.ask-panel__select .select {
  min-height: 40px;
}

.ask-panel__suggestions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  margin-top: 14px;
}

.ask-panel__suggestions > span {
  margin-right: 2px;
  font-size: 10px;
}

.ask-panel__suggestions button {
  display: inline-flex;
  min-height: 28px;
  align-items: center;
  gap: 5px;
  border: 1px solid var(--line);
  border-radius: 999px;
  background: transparent;
  padding: 0 9px;
  color: var(--muted-strong);
  font-size: 10px;
  cursor: pointer;
  transition: background 150ms var(--ease), color 150ms var(--ease), border-color 150ms var(--ease);
}

.ask-panel__suggestions button:hover {
  border-color: var(--line-strong);
  background: var(--surface-raised);
  color: var(--ink);
}

.workflow-panel {
  padding: 22px;
}

.workflow-panel__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.workflow-panel__head h2 {
  margin-top: 4px;
  font-size: 18px;
}

.workflow-panel__index {
  color: var(--muted);
  font-size: 10px;
}

.workflow-list {
  display: flex;
  flex-direction: column;
  gap: 0;
  margin: 18px 0 0;
  padding: 0;
  list-style: none;
}

.workflow-list li {
  display: grid;
  grid-template-columns: 28px minmax(0, 1fr);
  gap: 10px;
  border-top: 1px solid var(--line);
  padding: 12px 0;
}

.workflow-list li > span {
  color: var(--sage-bright);
  font-family: var(--font-mono);
  font-size: 10px;
}

.workflow-list div {
  display: flex;
  flex-direction: column;
}

.workflow-list strong {
  font-size: 12px;
  font-weight: 500;
}

.workflow-list small {
  margin-top: 2px;
  color: var(--muted);
  font-size: 10px;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-top: 16px;
}

.dashboard-bottom {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(300px, 0.75fr);
  gap: 16px;
  margin-top: 16px;
}

.recent-documents,
.recent-sessions {
  padding: 20px;
}

.text-link {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--muted-strong);
  font-size: 11px;
  transition: color 150ms var(--ease);
}

.text-link:hover {
  color: var(--ink);
}

.recent-doc-list,
.session-mini-list {
  display: flex;
  flex-direction: column;
}

.recent-doc,
.session-mini {
  display: flex;
  min-height: 54px;
  align-items: center;
  gap: 10px;
  border-top: 1px solid var(--line);
  color: var(--ink-soft);
  transition: background 150ms var(--ease);
}

.recent-doc:first-child,
.session-mini:first-child {
  border-top: 0;
}

.recent-doc:hover,
.session-mini:hover {
  background: rgba(255, 255, 255, 0.025);
}

.recent-doc__icon,
.session-mini__icon {
  display: grid;
  width: 30px;
  height: 30px;
  flex: 0 0 30px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  color: var(--muted);
}

.recent-doc__copy,
.session-mini > span:nth-child(2) {
  min-width: 0;
  flex: 1;
}

.recent-doc__copy strong,
.recent-doc__copy small,
.session-mini strong,
.session-mini small {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-doc__copy strong,
.session-mini strong {
  font-weight: 500;
}

.recent-doc__copy small,
.session-mini small {
  margin-top: 2px;
  color: var(--muted);
  font-size: 10px;
}

.recent-doc__time {
  width: 72px;
  flex: 0 0 72px;
  color: var(--muted);
  font-size: 10px;
  text-align: right;
}

@media (max-width: 1120px) {
  .workspace-grid,
  .dashboard-bottom {
    grid-template-columns: 1fr;
  }

  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .ask-panel,
  .workflow-panel,
  .recent-documents,
  .recent-sessions {
    padding: 16px;
  }

  .ask-panel__controls {
    align-items: stretch;
    flex-direction: column;
  }

  .ask-panel__select {
    min-width: 0;
  }

  .ask-panel__controls .btn {
    width: 100%;
  }

  .ask-panel__suggestions {
    align-items: stretch;
    flex-direction: column;
  }

  .ask-panel__suggestions button {
    justify-content: space-between;
  }

  .recent-doc__time {
    display: none;
  }
}
</style>
