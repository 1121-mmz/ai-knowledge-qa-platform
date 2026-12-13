<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  BadgeCheck,
  BookOpen,
  Check,
  ChevronRight,
  FileText,
  LoaderCircle,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
  X
} from '@lucide/vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { relativeTime } from '../utils/format'
import EmptyState from '../components/EmptyState.vue'
import PageHeader from '../components/PageHeader.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const actionLoading = ref('')
const pendingDocuments = ref([])
const selectedId = ref('')
const detail = ref(null)
const chunks = ref([])
const detailLoading = ref(false)
const remark = ref('')

const selectedDocument = computed(() =>
  pendingDocuments.value.find((doc) => String(doc.docId) === String(selectedId.value))
)

async function loadPending(focusId = '') {
  loading.value = true
  try {
    const result = await api.listDocuments({ page: 1, size: 50, status: 4 })
    pendingDocuments.value = result?.records || []
    const targetId =
      focusId ||
      route.query.docId ||
      pendingDocuments.value[0]?.docId ||
      ''
    if (targetId) await selectDocument(targetId)
    else {
      selectedId.value = ''
      detail.value = null
      chunks.value = []
    }
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    loading.value = false
  }
}

async function selectDocument(docId) {
  selectedId.value = docId
  detailLoading.value = true
  remark.value = ''
  try {
    const [detailResult, chunkResult] = await Promise.all([
      api.getDocument(docId),
      api.getDocumentChunks(docId)
    ])
    detail.value = detailResult
    chunks.value = chunkResult || []
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    detailLoading.value = false
  }
}

async function review(approved) {
  if (!selectedId.value) return
  if (!approved && !remark.value.trim()) {
    pushToast('驳回文档时请填写原因', 'warning')
    return
  }
  actionLoading.value = approved ? 'approve' : 'reject'
  try {
    await api.reviewDocument(selectedId.value, {
      approved,
      remark: remark.value.trim()
    })
    pushToast(approved ? '文档已审核发布' : '文档已驳回并回到草稿', 'success')
    const currentIndex = pendingDocuments.value.findIndex(
      (doc) => String(doc.docId) === String(selectedId.value)
    )
    const remaining = pendingDocuments.value.filter(
      (doc) => String(doc.docId) !== String(selectedId.value)
    )
    pendingDocuments.value = remaining
    const next = remaining[Math.min(currentIndex, remaining.length - 1)]
    if (next) await selectDocument(next.docId)
    else {
      selectedId.value = ''
      detail.value = null
      chunks.value = []
    }
    if (route.query.docId) router.replace({ name: 'review' })
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    actionLoading.value = ''
  }
}

onMounted(() => loadPending())
</script>

<template>
  <div class="review-page">
    <PageHeader
      eyebrow="Publishing control"
      title="审核中心"
      description="检查解析结果与分块质量。审核通过后，文档才会进入 RAG 向量索引。"
    >
      <template #actions>
        <button class="btn btn--secondary" type="button" :disabled="loading" @click="loadPending(selectedId)">
          <RefreshCw :size="15" />
          刷新待审核
        </button>
        <RouterLink to="/documents" class="btn btn--ghost">打开文档库</RouterLink>
      </template>
    </PageHeader>

    <section class="review-flow" aria-label="发布状态流程">
      <div class="review-flow__step done"><span>01</span><strong>解析分块</strong></div>
      <ChevronRight :size="14" aria-hidden="true" />
      <div class="review-flow__step active"><span>02</span><strong>人工审核</strong></div>
      <ChevronRight :size="14" aria-hidden="true" />
      <div class="review-flow__step"><span>03</span><strong>发布索引</strong></div>
      <ChevronRight :size="14" aria-hidden="true" />
      <div class="review-flow__step"><span>04</span><strong>参与问答</strong></div>
    </section>

    <div v-if="loading" class="surface review-loading">
      <div class="loading-line"></div>
      <span class="muted">正在读取待审核文档</span>
    </div>

    <div v-else-if="pendingDocuments.length" class="review-layout">
      <aside class="review-queue surface" aria-label="待审核文档">
        <div class="review-queue__head">
          <div>
            <h2>待审核队列</h2>
            <p>{{ pendingDocuments.length }} 篇文档等待处理</p>
          </div>
          <BadgeCheck :size="18" aria-hidden="true" />
        </div>
        <div class="review-queue__list">
          <button
            v-for="doc in pendingDocuments"
            :key="doc.docId"
            class="review-queue__item"
            :class="{ active: String(selectedId) === String(doc.docId) }"
            type="button"
            @click="selectDocument(doc.docId)"
          >
            <span class="review-queue__icon" aria-hidden="true"><FileText :size="16" /></span>
            <span>
              <strong>{{ doc.title }}</strong>
              <small>{{ doc.kbName }} · {{ relativeTime(doc.updatedAt || doc.createdAt) }}</small>
            </span>
            <ChevronRight :size="14" />
          </button>
        </div>
      </aside>

      <main class="review-detail surface">
        <div v-if="detailLoading" class="review-loading">
          <div class="loading-line"></div>
          <span class="muted">正在读取文档内容</span>
        </div>

        <template v-else-if="detail">
          <header class="review-detail__head">
            <div>
              <span class="eyebrow">Pending review</span>
              <h2>{{ detail.title }}</h2>
              <p>{{ selectedDocument?.kbName }} · {{ chunks.length }} 个分块 · #{{ detail.docId }}</p>
            </div>
            <span class="status-pill status-pill--warning"><span class="status-pill__dot"></span>待审核</span>
          </header>

          <div class="review-checks">
            <div>
              <Check :size="16" aria-hidden="true" />
              <span><strong>正文已解析</strong><small>文本可用于后续检索</small></span>
            </div>
            <div>
              <Check :size="16" aria-hidden="true" />
              <span><strong>分块已生成</strong><small>共 {{ chunks.length }} 个分块</small></span>
            </div>
            <div>
              <ShieldCheck :size="16" aria-hidden="true" />
              <span><strong>尚未进入 RAG</strong><small>审核通过后才会索引</small></span>
            </div>
          </div>

          <section class="review-section">
            <div class="section-head">
              <div>
                <h3>正文预览</h3>
                <p>确认正文提取完整且没有乱码</p>
              </div>
            </div>
            <p class="review-preview">{{ detail.content || '暂无正文内容' }}</p>
          </section>

          <section class="review-section">
            <div class="section-head">
              <div>
                <h3>分块抽样</h3>
                <p>前 6 个分块展示，用于确认切分边界</p>
              </div>
              <span class="mono muted">{{ chunks.length }} chunks</span>
            </div>
            <div class="review-chunks">
              <details v-for="chunk in chunks.slice(0, 6)" :key="chunk.chunkId" class="chunk-row">
                <summary>
                  <span>分块 {{ chunk.chunkIndex + 1 }}</span>
                  <span class="mono">{{ chunk.tokenCount }} tokens</span>
                </summary>
                <p>{{ chunk.content }}</p>
              </details>
            </div>
          </section>

          <section class="review-decision">
            <label class="field">
              <span>审核备注</span>
              <textarea
                v-model="remark"
                class="textarea"
                placeholder="通过时可留空；驳回时请写明原因。"
              ></textarea>
            </label>
            <div class="review-decision__actions">
              <button
                class="btn btn--danger"
                type="button"
                :disabled="Boolean(actionLoading)"
                @click="review(false)"
              >
                <LoaderCircle v-if="actionLoading === 'reject'" class="spin" :size="15" />
                <RotateCcw v-else :size="15" />
                驳回并返回草稿
              </button>
              <button
                class="btn btn--primary"
                type="button"
                :disabled="Boolean(actionLoading)"
                @click="review(true)"
              >
                <LoaderCircle v-if="actionLoading === 'approve'" class="spin" :size="15" />
                <Check v-else :size="15" />
                审核通过并发布
              </button>
            </div>
          </section>
        </template>
      </main>
    </div>

    <section v-else class="surface">
      <EmptyState
        title="待审核队列为空"
        description="所有文档都已处理完成。新上传的文档进入待审核后会出现在这里。"
      >
        <RouterLink to="/documents/upload" class="btn btn--primary btn--compact">上传文档</RouterLink>
      </EmptyState>
    </section>
  </div>
</template>

<style scoped>
.review-flow {
  display: flex;
  min-height: 52px;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--surface);
  padding: 0 16px;
  color: var(--muted);
}

.review-flow__step {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 11px;
}

.review-flow__step span {
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 9px;
}

.review-flow__step.done,
.review-flow__step.active {
  color: var(--ink-soft);
}

.review-flow__step.active span,
.review-flow__step.done span {
  color: var(--sage-bright);
}

.review-loading {
  display: flex;
  min-height: 260px;
  flex-direction: column;
  justify-content: center;
  gap: 12px;
  padding: 24px;
}

.review-layout {
  display: grid;
  grid-template-columns: 290px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.review-queue {
  overflow: hidden;
}

.review-queue__head {
  display: flex;
  min-height: 66px;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border-bottom: 1px solid var(--line);
  padding: 0 16px;
  color: var(--muted);
}

.review-queue__head h2 {
  color: var(--ink);
  font-size: 16px;
}

.review-queue__head p {
  margin-top: 2px;
  font-size: 10px;
}

.review-queue__list {
  max-height: 720px;
  overflow-y: auto;
}

.review-queue__item {
  display: flex;
  width: 100%;
  min-height: 62px;
  align-items: center;
  gap: 9px;
  border: 0;
  border-bottom: 1px solid var(--line);
  background: transparent;
  padding: 10px 14px;
  color: var(--muted-strong);
  text-align: left;
  cursor: pointer;
  transition: background 150ms var(--ease), color 150ms var(--ease);
}

.review-queue__item:hover,
.review-queue__item.active {
  background: var(--sage-soft);
  color: var(--ink);
}

.review-queue__icon {
  display: grid;
  width: 30px;
  height: 30px;
  flex: 0 0 30px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  color: var(--sage-bright);
}

.review-queue__item > span:nth-child(2) {
  min-width: 0;
  flex: 1;
}

.review-queue__item strong,
.review-queue__item small {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.review-queue__item strong {
  font-size: 11px;
  font-weight: 500;
}

.review-queue__item small {
  margin-top: 3px;
  color: var(--muted);
  font-size: 9px;
}

.review-detail {
  padding: 22px;
}

.review-detail__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.review-detail__head h2 {
  font-size: 23px;
}

.review-detail__head p {
  margin-top: 5px;
  color: var(--muted);
  font-size: 10px;
}

.review-checks {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin-top: 20px;
}

.review-checks > div {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  padding: 11px;
  color: var(--sage-bright);
}

.review-checks span {
  display: flex;
  flex-direction: column;
}

.review-checks strong {
  color: var(--ink-soft);
  font-size: 10px;
  font-weight: 500;
}

.review-checks small {
  margin-top: 2px;
  color: var(--muted);
  font-size: 9px;
}

.review-section {
  margin-top: 24px;
}

.review-section h3 {
  font-size: 14px;
}

.review-preview {
  max-height: 230px;
  overflow-y: auto;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: #20201f;
  padding: 14px;
  color: var(--muted-strong);
  font-size: 12px;
  line-height: 1.78;
  white-space: pre-wrap;
}

.review-chunks {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.chunk-row {
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: #20201f;
}

.chunk-row summary {
  display: flex;
  min-height: 40px;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 0 11px;
  color: var(--muted-strong);
  font-size: 10px;
  cursor: pointer;
}

.chunk-row p {
  border-top: 1px solid var(--line);
  padding: 10px 11px;
  color: var(--muted);
  font-size: 10px;
  line-height: 1.65;
}

.review-decision {
  margin-top: 24px;
  border-top: 1px solid var(--line);
  padding-top: 18px;
}

.review-decision__actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 12px;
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
  .review-layout {
    grid-template-columns: 1fr;
  }

  .review-queue__list {
    display: grid;
    max-height: none;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .review-queue__item {
    border-right: 1px solid var(--line);
  }
}

@media (max-width: 680px) {
  .review-flow {
    overflow-x: auto;
    white-space: nowrap;
  }

  .review-queue__list,
  .review-checks {
    grid-template-columns: 1fr;
  }

  .review-detail {
    padding: 16px;
  }

  .review-detail__head {
    flex-direction: column;
  }

  .review-decision__actions {
    flex-direction: column;
  }

  .review-decision__actions .btn {
    width: 100%;
  }
}
</style>
