<template>
  <div class="upload-wrap">
    <div class="upload-card">
      <h3>知识库文档上传</h3>
      <p class="tip">支持：PDF、TXT、Markdown</p>

      <div class="file-row">
        <input type="file" ref="fileRef" @change="onFileChange" accept=".pdf,.txt,.md" hidden />
        <button class="btn-select" @click="fileRef.click()">选择文件</button>
        <span class="filename" v-if="fileName">{{ fileName }}</span>
      </div>

      <button class="btn-upload" @click="handleUpload" :disabled="!fileRaw || uploading">
        {{ uploading ? '上传中...' : '上传文件到知识库' }}
      </button>

      <div class="msg" :class="msgType" v-if="msg">
        {{ msg }}
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
const fileRef = ref(null)
const fileRaw = ref(null)
const fileName = ref('')
const uploading = ref(false)
const msg = ref('')
const msgType = ref('')

const onFileChange = (e) => {
  const f = e.target.files[0]
  if (!f) return
  fileRaw.value = f
  fileName.value = f.name
  msg.value = ''
}

const handleUpload = async () => {
  if (!fileRaw.value) {
    msg.value = '请先选择文件'
    msgType.value = 'error'
    return
  }
  uploading.value = true
  msg.value = ''
  const form = new FormData()
  form.append('file', fileRaw.value)
  try {
    const res = await fetch('http://127.0.0.1:8000/upload', {
      method: 'POST',
      body: form
    })
    const data = await res.json()
    if (res.ok && data.code === 200) {
      msg.value = `上传成功，分片数：${data.chunk_count}`
      msgType.value = 'success'
      fileRaw.value = null
      fileName.value = ''
      fileRef.value.value = ''
    } else {
      msg.value = data.msg || data.detail || '上传失败'
      msgType.value = 'error'
    }
  } catch (err) {
    msg.value = '上传失败，请检查RAG服务是否开启'
    msgType.value = 'error'
  } finally {
    uploading.value = false
  }
}
</script>

<style scoped>
.upload-wrap {
  padding:20px;
}
.upload-card {
  max-width:650px;
  border:1px solid #e5e7eb;
  border-radius:12px;
  padding:24px;
  background:#fff;
  box-shadow: 0 2px 10px #00000008;
}
h3 {
  margin:0 0 8px;
  font-size:19px;
}
.tip {
  color:#6b7280;
  font-size:14px;
  margin-bottom:20px;
}
.file-row {
  display:flex;
  align-items:center;
  gap:10px;
  margin-bottom:16px;
}
.btn-select {
  border:1px solid #d1d5db;
  background:#f9fafb;
  padding:8px 14px;
  border-radius:7px;
  cursor:pointer;
}
.filename {
  color:#334155;
  font-size:14px;
}
.btn-upload {
  background:#2563eb;
  color:white;
  border:none;
  padding:10px 20px;
  border-radius:7px;
  cursor:pointer;
}
.btn-upload:disabled {
  background:#93b0ee;
  cursor:not-allowed;
}
.msg {
  margin-top:16px;
  font-size:14px;
}
.msg.success {
  color:#16a34a;
}
.msg.error {
  color:#dc2626;
}
</style>
