<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Archive,
  BookOpen,
  ChevronLeft,
  ChevronRight,
  FileText,
  Filter,
  LoaderCircle,
  RefreshCw,
  Search,
  UploadCloud,
  X
} from '@lucide/vue'
import { api } from '../api/client'
import { useAuthStore } from '../stores/auth'
import { pushToast } from '../composables/useToast'
import { fileSize, formatDate, relativeTime } from '../utils/format'
import EmptyState from '../components/EmptyState.vue'
import PageHeader from '../components/PageHeader.vue'
import StatusPill from '../components/StatusPill.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(true)
const documents = ref([])
const knowledgeBases = ref([])
const total = ref(0)
const pages = ref(0)
const dialogRef = ref(null)
const detailLoading = ref(false)
const detail = ref(null)
const chunks = ref([])
const archiveLoading = ref('')
const filters = reactive({
  keyword: '',
  kbId: '',
  status: '',
  page: 1,
  size: 10
})

const statusOptions = [
  { value: '', label: '全部状态' },
  { value: 1, label: '已发布' },
  { value: 4, label: '待审核' },
  { value: 0, label: '草稿' },
  { value: 2, label: '处理中' },
  { value: 3, label: '处理失败' },
  { value: 5, label: '已归档' }
]

async function loadDocuments() {
  loading.value = true
  try {
    const result = await api.listDocuments(filters)
    documents.value = result?.records || []
    total.value = Number(result?.total || 0)
    pages.value = Number(result?.pages || 0)
    if (route.query.focus) {
      const match = documents.value.find(
        (item) => String(item.docId) === String(route.query.focus)
      )
      if (match) openDetail(match)
    }
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    loading.value = false
  }
}

function search() {
  filters.page = 1
  loadDocuments()
}

function resetFilters() {
  filters.keyword = ''
  filters.kbId = ''
  filters.status = ''
  filters.page = 1
  loadDocuments()
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > pages.value) return
  filters.page = nextPage
  loadDocuments()
}

async function openDetail(doc) {
  detail.value = doc
  chunks.value = []
  dialogRef.value?.showModal()
  detailLoading.value = true
  try {
    const [detailResult, chunkResult] = await Promise.all([
      api.getDocument(doc.docId),
      api.getDocumentChunks(doc.docId)
    ])
    detail.value = { ...doc, ...detailResult }
    chunks.value = chunkResult || []
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    detailLoading.value = false
  }
}

function closeDetail() {
  dialogRef.value?.close()
  if (route.query.focus) router.replace({ name: 'documents' })
}

async function archiveDocument(doc) {
  if (!window.confirm(`确定归档“${doc.title}”吗？归档后不再参与问答检索。`)) return
  archiveLoading.value = String(doc.docId)
  try {
    await api.archiveDocument(doc.docId)
    pushToast('文档已归档', 'success')
    closeDetail()
    await loadDocuments()
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    archiveLoading.value = ''
  }
}

onMounted(async () => {
  try {
    knowledgeBases.value = await api.listKnowledgeBases()
  } catch (error) {
    pushToast(error.message, 'error')
  }
  await loadDocuments()
})
</script>

<template>
  <div class="documents-page">
    <PageHeader
      eyebrow="Knowledge library"
      title="文档库"
      description="浏览、筛选并检查知识库文档。只有已发布内容会进入 RAG 问答。"
    >
      <template #actions>
        <button class="btn btn--secondary" type="button" @click="loadDocuments">
          <RefreshCw :size="15" />
          刷新
        </button>
        <RouterLink v-if="auth.canManage" to="/documents/upload" class="btn btn--primary">
          <UploadCloud :size="16" />
          上传文档
        </RouterLink>
      </template>
    </PageHeader>

    <section class="surface document-toolbar" aria-label="文档筛选">
      <div class="search-box">
        <Search :size="17" aria-hidden="true" />
        <label class="sr-only" for="document-search">搜索文档</label>
        <input
          id="document-search"
          v-model="filters.keyword"
          class="input"
          placeholder="按标题搜索文档"
          @keydown.enter="search"
        />
      </div>
      <label class="filter-field">
        <span>知识库</span>
        <select v-model="filters.kbId" class="select" @change="search">
          <option value="">全部知识库</option>
          <option v-for="kb in knowledgeBases" :key="kb.kbId" :value="kb.kbId">
            {{ kb.kbName }}
          </option>
        </select>
      </label>
      <label class="filter-field">
        <span>状态</span>
        <select v-model="filters.status" class="select" @change="search">
          <option v-for="option in statusOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </label>
      <button class="btn btn--primary btn--compact" type="button" @click="search">
        <Filter :size="15" />
        应用筛选
      </button>
      <button class="btn btn--ghost btn--compact" type="button" @click="resetFilters">清除</button>
    </section>

    <section class="surface document-table">
      <div class="document-table__head">
        <div>
          <h2>全部文档</h2>
          <p>共 {{ total }} 条记录</p>
        </div>
        <span class="mono muted">{{ filters.page }} / {{ pages || 1 }}</span>
      </div>

      <div v-if="loading" class="document-loading">
        <div class="loading-line"></div>
        <span class="muted">正在读取文档</span>
      </div>

      <div v-else-if="documents.length" class="table-wrap">
        <table class="data-table document-table__desktop">
          <thead>
            <tr>
              <th>文档</th>
              <th>知识库</th>
              <th>状态</th>
              <th>分块</th>
              <th>上传人</th>
              <th>更新时间</th>
              <th><span class="sr-only">操作</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="doc in documents" :key="doc.docId">
              <td>
                <button class="table-title document-title-button" type="button" @click="openDetail(doc)">
                  <span class="table-title__icon" aria-hidden="true"><FileText :size="16" /></span>
                  <span class="table-title__copy">
                    <strong>{{ doc.title }}</strong>
                    <span>#{{ doc.docId }}</span>
                  </span>
                </button>
              </td>
              <td>{{ doc.kbName || '—' }}</td>
              <td><StatusPill :status="doc.status" /></td>
              <td class="mono">{{ doc.chunkCount }}</td>
              <td>{{ doc.uploaderName || '—' }}</td>
              <td>{{ relativeTime(doc.updatedAt || doc.createdAt) }}</td>
              <td class="document-actions">
                <button class="text-button" type="button" @click="openDetail(doc)">查看</button>
                <RouterLink
                  v-if="auth.canManage && doc.status === 4"
                  :to="{ name: 'review', query: { docId: doc.docId } }"
                  class="text-button"
                >
                  审核
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>

        <div class="document-card-list">
          <article v-for="doc in documents" :key="doc.docId" class="document-mobile-card">
            <button class="table-title document-title-button" type="button" @click="openDetail(doc)">
              <span class="table-title__icon" aria-hidden="true"><FileText :size="16" /></span>
              <span class="table-title__copy">
                <strong>{{ doc.title }}</strong>
                <span>{{ doc.kbName }} · {{ doc.chunkCount }} 个分块</span>
              </span>
            </button>
            <div class="document-mobile-card__meta">
              <StatusPill :status="doc.status" />
              <span>{{ relativeTime(doc.updatedAt || doc.createdAt) }}</span>
            </div>
          </article>
        </div>
      </div>

      <EmptyState
        v-else
        title="没有匹配的文档"
        description="调整搜索关键词或筛选条件，或上传一篇新的知识文档。"
      >
        <RouterLink v-if="auth.canManage" to="/documents/upload" class="btn btn--primary btn--compact">
          上传文档
        </RouterLink>
      </EmptyState>

      <footer v-if="total > 0" class="pagination">
        <span class="pagination__label">第 {{ filters.page }} 页，共 {{ pages }} 页</span>
        <button class="icon-button" type="button" aria-label="上一页" :disabled="filters.page <= 1" @click="changePage(filters.page - 1)">
          <ChevronLeft :size="17" />
        </button>
        <button class="icon-button" type="button" aria-label="下一页" :disabled="filters.page >= pages" @click="changePage(filters.page + 1)">
          <ChevronRight :size="17" />
        </button>
      </footer>
    </section>

    <dialog ref="dialogRef" class="document-dialog" @cancel.prevent="closeDetail">
      <div class="document-dialog__shell">
        <header class="document-dialog__head">
          <div>
            <span class="eyebrow">Document detail</span>
            <h2>{{ detail?.title }}</h2>
            <p>{{ detail?.kbName }} · {{ formatDate(detail?.updatedAt || detail?.createdAt) }}</p>
          </div>
          <button class="icon-button" type="button" aria-label="关闭文档详情" @click="closeDetail">
            <X :size="18" />
          </button>
        </header>

        <div v-if="detailLoading" class="document-loading">
          <div class="loading-line"></div>
          <span class="muted">正在读取文档正文</span>
        </div>

        <div v-else class="document-dialog__body">
          <div class="document-detail-meta">
            <StatusPill :status="detail?.status" />
            <span><BookOpen :size="14" /> {{ detail?.chunkCount }} 个分块</span>
            <span>{{ fileSize(detail?.fileSize) }}</span>
            <span class="mono">#{{ detail?.docId }}</span>
          </div>
          <section>
            <h3>正文预览</h3>
            <p class="document-preview">{{ detail?.content || '暂无正文内容' }}</p>
          </section>
          <section>
            <h3>分块索引</h3>
            <div v-if="chunks.length" class="chunk-list">
              <details v-for="chunk in chunks.slice(0, 10)" :key="chunk.chunkId" class="chunk-row">
                <summary>
                  <span>分块 {{ chunk.chunkIndex + 1 }}</span>
                  <span class="mono">{{ chunk.tokenCount }} tokens</span>
                </summary>
                <p>{{ chunk.content }}</p>
              </details>
            </div>
            <p v-else class="muted">暂无分块数据</p>
          </section>
        </div>

        <footer class="document-dialog__foot">
          <RouterLink
            v-if="auth.canManage && detail?.status === 4"
            :to="{ name: 'review', query: { docId: detail.docId } }"
            class="btn btn--primary"
            @click="closeDetail"
          >
            前往审核
          </RouterLink>
          <button
            v-if="auth.canManage && detail?.status === 1"
            class="btn btn--danger"
            type="button"
            :disabled="archiveLoading === String(detail?.docId)"
            @click="archiveDocument(detail)"
          >
            <LoaderCircle v-if="archiveLoading === String(detail?.docId)" class="spin" :size="15" />
            <Archive v-else :size="15" />
            归档文档
          </button>
          <button class="btn btn--secondary" type="button" @click="closeDetail">关闭</button>
        </footer>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.document-toolbar {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding: 14px;
}

.filter-field {
  display: flex;
  min-width: 150px;
  flex-direction: column;
  gap: 5px;
}

.filter-field > span {
  color: var(--muted);
  font-size: 10px;
}

.filter-field .select {
  min-height: 38px;
}

.document-table {
  margin-top: 16px;
  overflow: hidden;
  min-width: 0;
  max-width: 100%;
}

.document-table__head {
  display: flex;
  min-height: 66px;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid var(--line);
  padding: 0 18px;
}

.document-table__head h2 {
  font-size: 17px;
}

.document-table__head p {
  margin-top: 2px;
  color: var(--muted);
  font-size: 10px;
}

.document-loading {
  display: flex;
  min-height: 220px;
  flex-direction: column;
  justify-content: center;
  gap: 12px;
  padding: 24px;
}

.document-table .data-table {
  min-width: 880px;
}

.document-title-button {
  display: flex;
  width: 100%;
  border: 0;
  background: transparent;
  padding: 0;
  text-align: left;
  cursor: pointer;
}

.document-title-button:hover .table-title__copy strong {
  color: var(--sage-bright);
}

.document-actions {
  white-space: nowrap;
}

.text-button {
  border: 0;
  background: transparent;
  color: var(--muted-strong);
  font-size: 11px;
  cursor: pointer;
}

.text-button:hover {
  color: var(--ink);
}

.document-card-list {
  display: none;
}

@media (max-width: 1180px) {
  .document-table__desktop {
    display: none;
  }

  .document-card-list {
    display: flex;
    flex-direction: column;
  }

  .document-mobile-card {
    border-bottom: 1px solid var(--line);
    padding: 14px 16px;
  }

  .document-mobile-card__meta {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-top: 10px;
    color: var(--muted);
    font-size: 10px;
  }
}

.document-dialog {
  width: min(760px, calc(100vw - 32px));
  max-height: min(820px, calc(100svh - 36px));
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  background: var(--surface);
  padding: 0;
  color: var(--ink);
  box-shadow: var(--shadow-float);
}

.document-dialog::backdrop {
  background: rgba(0, 0, 0, 0.68);
}

.document-dialog__shell {
  display: flex;
  max-height: inherit;
  flex-direction: column;
}

.document-dialog__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid var(--line);
  padding: 20px 22px;
}

.document-dialog__head h2 {
  font-size: 22px;
}

.document-dialog__head p {
  margin-top: 5px;
  color: var(--muted);
  font-size: 11px;
}

.document-dialog__body {
  display: flex;
  flex-direction: column;
  gap: 22px;
  overflow-y: auto;
  padding: 20px 22px;
}

.document-detail-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  color: var(--muted);
  font-size: 10px;
}

.document-detail-meta > span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.document-dialog__body h3 {
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 500;
}

.document-preview {
  max-height: 180px;
  overflow-y: auto;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: #20201f;
  padding: 12px;
  color: var(--muted-strong);
  font-size: 12px;
  line-height: 1.75;
  white-space: pre-wrap;
}

.chunk-list {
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
  font-size: 11px;
  cursor: pointer;
}

.chunk-row p {
  border-top: 1px solid var(--line);
  padding: 10px 11px;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.65;
}

.document-dialog__foot {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  border-top: 1px solid var(--line);
  padding: 14px 22px;
}

.spin {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 820px) {
  .document-toolbar {
    align-items: stretch;
    flex-wrap: wrap;
  }

  .filter-field {
    min-width: calc(50% - 4px);
    flex: 1;
  }

}

@media (max-width: 520px) {
  .filter-field {
    min-width: 100%;
  }

  .document-toolbar > .btn {
    flex: 1;
  }

  .document-dialog__head,
  .document-dialog__body,
  .document-dialog__foot {
    padding-right: 16px;
    padding-left: 16px;
  }

  .document-dialog__foot {
    flex-wrap: wrap;
  }

  .document-dialog__foot .btn {
    flex: 1;
  }
}
</style>
