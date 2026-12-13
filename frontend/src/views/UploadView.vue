<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Check,
  CircleAlert,
  FileText,
  FileUp,
  LoaderCircle,
  ShieldCheck,
  UploadCloud,
  X
} from '@lucide/vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { fileSize } from '../utils/format'
import PageHeader from '../components/PageHeader.vue'
import StatusPill from '../components/StatusPill.vue'

const router = useRouter()
const fileInput = ref(null)
const dragging = ref(false)
const uploading = ref(false)
const loadingMeta = ref(true)
const knowledgeBases = ref([])
const categories = ref([])
const tags = ref([])
const uploadResult = ref(null)
const file = ref(null)
const error = ref('')
const form = reactive({
  kbId: '',
  categoryId: '',
  title: '',
  selectedTags: [],
  submitReview: true
})

const accepted = '.pdf,.txt,.md'
const canSubmit = computed(() => file.value && form.kbId && form.title.trim() && !uploading.value)

async function loadMeta() {
  loadingMeta.value = true
  try {
    const [kbList, tagList] = await Promise.all([api.listKnowledgeBases(), api.listTags()])
    knowledgeBases.value = kbList || []
    tags.value = tagList || []
    form.kbId = knowledgeBases.value[0]?.kbId || ''
    if (form.kbId) await loadCategories()
  } catch (err) {
    error.value = err.message
  } finally {
    loadingMeta.value = false
  }
}

async function loadCategories() {
  form.categoryId = ''
  if (!form.kbId) {
    categories.value = []
    return
  }
  try {
    categories.value = (await api.listCategories(form.kbId)) || []
  } catch {
    categories.value = []
  }
}

function setFile(nextFile) {
  if (!nextFile) return
  const extension = nextFile.name.split('.').pop()?.toLowerCase()
  if (!['pdf', 'txt', 'md'].includes(extension || '')) {
    error.value = '只支持 PDF、TXT 和 Markdown 文件'
    return
  }
  file.value = nextFile
  form.title = nextFile.name.replace(/\.[^.]+$/, '')
  error.value = ''
  uploadResult.value = null
}

function onFileChange(event) {
  setFile(event.target.files?.[0])
}

function onDrop(event) {
  dragging.value = false
  setFile(event.dataTransfer.files?.[0])
}

function clearFile() {
  file.value = null
  form.title = ''
  if (fileInput.value) fileInput.value.value = ''
}

function toggleTag(tagId) {
  const existing = form.selectedTags.indexOf(tagId)
  if (existing >= 0) form.selectedTags.splice(existing, 1)
  else form.selectedTags.push(tagId)
}

async function submit() {
  if (!file.value || !form.kbId || !form.title.trim()) {
    error.value = '请完整选择文件、知识库和文档标题'
    return
  }
  uploading.value = true
  error.value = ''
  try {
    const data = new FormData()
    data.append('file', file.value)
    data.append('kbId', form.kbId)
    data.append('title', form.title.trim())
    data.append('submitReview', String(form.submitReview))
    if (form.categoryId) data.append('categoryId', form.categoryId)
    form.selectedTags.forEach((tagId) => {
      const tag = tags.value.find((item) => item.tagId === tagId)
      if (tag) data.append('tags', tag.tagName)
    })
    uploadResult.value = await api.uploadDocument(data)
    pushToast('文档上传成功，已写入分块记录', 'success')
  } catch (err) {
    error.value = err.message
  } finally {
    uploading.value = false
  }
}

onMounted(loadMeta)
</script>

<template>
  <div class="upload-page">
    <PageHeader
      eyebrow="Document intake"
      title="上传文档"
      description="文档会先解析并分块，再进入待审核状态。审核通过后才会写入 RAG 向量库。"
    >
      <template #actions>
        <button class="btn btn--secondary" type="button" @click="router.push('/documents')">
          查看文档库
        </button>
      </template>
    </PageHeader>

    <div v-if="uploadResult" class="upload-success surface">
      <span class="upload-success__icon" aria-hidden="true"><Check :size="22" /></span>
      <div>
        <h2>文档已进入处理链路</h2>
        <p>系统已保存正文并生成分块，当前状态会由知识库管理员继续审核。</p>
        <div class="upload-success__meta">
          <StatusPill :status="uploadResult.status" />
          <span>{{ uploadResult.chunkCount }} 个分块</span>
          <span class="mono">#{{ uploadResult.docId }}</span>
        </div>
      </div>
      <button class="btn btn--primary" type="button" @click="router.push('/documents')">
        查看文档
      </button>
    </div>

    <form class="upload-layout" @submit.prevent="submit">
      <section class="upload-main surface">
        <div class="section-head">
          <div>
            <h2>选择知识文件</h2>
            <p>支持 PDF、TXT、Markdown，单个文件不超过 20MB</p>
          </div>
          <span class="mono muted">Step 01</span>
        </div>

        <input ref="fileInput" type="file" :accept="accepted" hidden @change="onFileChange" />
        <div
          class="drop-zone"
          :class="{ 'is-dragging': dragging, 'has-file': file }"
          @dragover.prevent="dragging = true"
          @dragleave.prevent="dragging = false"
          @drop.prevent="onDrop"
          @click="fileInput?.click()"
          role="button"
          tabindex="0"
          @keydown.enter.prevent="fileInput?.click()"
        >
          <template v-if="file">
            <span class="drop-zone__icon" aria-hidden="true"><FileText :size="24" /></span>
            <div class="drop-zone__file">
              <strong>{{ file.name }}</strong>
              <span>{{ fileSize(file.size) }} · 点击更换文件</span>
            </div>
            <button
              class="icon-button drop-zone__remove"
              type="button"
              aria-label="移除文件"
              @click.stop="clearFile"
            >
              <X :size="16" />
            </button>
          </template>
          <template v-else>
            <span class="drop-zone__icon" aria-hidden="true"><UploadCloud :size="25" /></span>
            <strong>拖放文件到这里，或点击选择</strong>
            <span>PDF / TXT / MD · 最大 20MB</span>
          </template>
        </div>

        <div class="upload-fields">
          <label class="field">
            <span>文档标题</span>
            <input v-model="form.title" class="input" placeholder="输入用于检索展示的标题" required />
          </label>
          <label class="field">
            <span>知识库</span>
            <select v-model="form.kbId" class="select" required @change="loadCategories">
              <option value="" disabled>选择知识库</option>
              <option v-for="kb in knowledgeBases" :key="kb.kbId" :value="kb.kbId">
                {{ kb.kbName }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>分类</span>
            <select v-model="form.categoryId" class="select">
              <option value="">不指定分类</option>
              <option v-for="category in categories" :key="category.categoryId" :value="category.categoryId">
                {{ category.categoryName }}
              </option>
            </select>
          </label>
          <label class="check-field">
            <input v-model="form.submitReview" type="checkbox" />
            <span>
              <strong>完成后立即提交审核</strong>
              <small>关闭后文档保存为草稿，可稍后手动提交。</small>
            </span>
          </label>
        </div>

        <div class="upload-tags">
          <span class="field-label">标签</span>
          <div class="tag-picker">
            <button
              v-for="tag in tags"
              :key="tag.tagId"
              type="button"
              class="tag-option"
              :class="{ active: form.selectedTags.includes(tag.tagId) }"
              @click="toggleTag(tag.tagId)"
            >
              <Check v-if="form.selectedTags.includes(tag.tagId)" :size="12" />
              {{ tag.tagName }}
            </button>
          </div>
        </div>

        <p v-if="error" class="form-message form-message--error" role="alert">{{ error }}</p>

        <div class="upload-actions">
          <span class="upload-actions__hint"><ShieldCheck :size="14" /> 文件内容只会写入当前知识库</span>
          <button class="btn btn--primary" type="submit" :disabled="!canSubmit">
            <LoaderCircle v-if="uploading" class="spin" :size="16" />
            <FileUp v-else :size="16" />
            {{ uploading ? '正在解析并分块' : '上传并处理文档' }}
          </button>
        </div>
      </section>

      <aside class="upload-aside">
        <section class="surface upload-guide">
          <span class="eyebrow">Processing</span>
          <h2>上传后会发生什么</h2>
          <ol>
            <li><span>01</span><div><strong>文本解析</strong><p>提取 PDF、TXT 或 Markdown 正文。</p></div></li>
            <li><span>02</span><div><strong>分块入库</strong><p>按 800 字符切分，保留 100 字符重叠。</p></div></li>
            <li><span>03</span><div><strong>等待审核</strong><p>文档只获得待审核状态，不立即进入问答。</p></div></li>
            <li><span>04</span><div><strong>发布索引</strong><p>审核通过后写入 ChromaDB，参与 Top-3 检索。</p></div></li>
          </ol>
        </section>
        <section class="surface upload-note">
          <CircleAlert :size="18" aria-hidden="true" />
          <div>
            <strong>同名内容不会覆盖旧记录</strong>
            <p>每次上传都会生成新的雪花 ID。确认内容重复时，请在文档库中归档旧版本。</p>
          </div>
        </section>
      </aside>
    </form>
  </div>
</template>

<style scoped>
.upload-success {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  margin-bottom: 16px;
  border-color: rgba(155, 179, 152, 0.22);
  background: var(--success-soft);
  padding: 18px;
}

.upload-success__icon {
  display: grid;
  width: 38px;
  height: 38px;
  flex: 0 0 38px;
  place-items: center;
  border: 1px solid rgba(155, 179, 152, 0.25);
  border-radius: var(--radius-sm);
  color: var(--success);
}

.upload-success > div {
  flex: 1;
}

.upload-success h2 {
  font-size: 17px;
}

.upload-success p {
  margin-top: 4px;
  color: var(--muted-strong);
  font-size: 11px;
}

.upload-success__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
  color: var(--muted);
  font-size: 10px;
}

.upload-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.45fr) minmax(280px, 0.65fr);
  gap: 16px;
}

.upload-main {
  padding: 22px;
}

.drop-zone {
  display: flex;
  min-height: 178px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 8px;
  border: 1px dashed var(--line-strong);
  border-radius: var(--radius);
  background: #20201f;
  color: var(--muted);
  cursor: pointer;
  transition: border-color 150ms var(--ease), background 150ms var(--ease);
}

.drop-zone:hover,
.drop-zone.is-dragging {
  border-color: var(--sage);
  background: var(--sage-soft);
}

.drop-zone.has-file {
  min-height: 116px;
  align-items: stretch;
  flex-direction: row;
  justify-content: flex-start;
  padding: 18px;
}

.drop-zone__icon {
  display: grid;
  width: 46px;
  height: 46px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  color: var(--sage-bright);
}

.drop-zone strong {
  color: var(--ink-soft);
  font-size: 13px;
  font-weight: 500;
}

.drop-zone span:not(.drop-zone__icon) {
  font-size: 10px;
}

.drop-zone__file {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  gap: 3px;
}

.drop-zone__file strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.drop-zone__remove {
  align-self: center;
}

.upload-fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  margin-top: 20px;
}

.check-field {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  padding: 11px;
  cursor: pointer;
}

.check-field input {
  margin: 3px 0 0;
  accent-color: var(--sage);
}

.check-field span {
  display: flex;
  flex-direction: column;
}

.check-field strong {
  color: var(--ink-soft);
  font-size: 11px;
  font-weight: 500;
}

.check-field small {
  margin-top: 2px;
  color: var(--muted);
  font-size: 9px;
}

.upload-tags {
  margin-top: 18px;
}

.field-label {
  display: block;
  margin-bottom: 7px;
  color: var(--muted-strong);
  font-size: 12px;
  font-weight: 500;
}

.tag-picker {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.tag-option {
  display: inline-flex;
  min-height: 29px;
  align-items: center;
  gap: 4px;
  border: 1px solid var(--line);
  border-radius: 999px;
  background: transparent;
  padding: 0 9px;
  color: var(--muted);
  font-size: 10px;
  cursor: pointer;
}

.tag-option:hover,
.tag-option.active {
  border-color: rgba(143, 166, 142, 0.3);
  background: var(--sage-soft);
  color: var(--sage-bright);
}

.upload-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: 22px;
  border-top: 1px solid var(--line);
  padding-top: 16px;
}

.upload-actions__hint {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--muted);
  font-size: 10px;
}

.upload-aside {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.upload-guide {
  padding: 20px;
}

.upload-guide h2 {
  margin-top: 5px;
  font-size: 17px;
}

.upload-guide ol {
  display: flex;
  flex-direction: column;
  gap: 0;
  margin: 17px 0 0;
  padding: 0;
  list-style: none;
}

.upload-guide li {
  display: grid;
  grid-template-columns: 25px minmax(0, 1fr);
  gap: 8px;
  border-top: 1px solid var(--line);
  padding: 12px 0;
}

.upload-guide li > span {
  color: var(--sage-bright);
  font-family: var(--font-mono);
  font-size: 9px;
}

.upload-guide strong {
  display: block;
  font-size: 11px;
  font-weight: 500;
}

.upload-guide p {
  margin-top: 2px;
  color: var(--muted);
  font-size: 10px;
  line-height: 1.55;
}

.upload-note {
  display: flex;
  gap: 10px;
  padding: 16px;
  color: var(--amber);
}

.upload-note > svg {
  flex: 0 0 auto;
  margin-top: 1px;
}

.upload-note strong {
  font-size: 11px;
  font-weight: 500;
}

.upload-note p {
  margin-top: 3px;
  color: var(--muted);
  font-size: 10px;
  line-height: 1.55;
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
  .upload-layout {
    grid-template-columns: 1fr;
  }

  .upload-aside {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 640px) {
  .upload-main {
    padding: 16px;
  }

  .upload-fields,
  .upload-aside {
    display: flex;
    flex-direction: column;
  }

  .upload-actions {
    align-items: stretch;
    flex-direction: column;
  }

  .upload-actions .btn {
    width: 100%;
  }

  .upload-success {
    flex-wrap: wrap;
  }

  .upload-success .btn {
    width: 100%;
  }
}
</style>
