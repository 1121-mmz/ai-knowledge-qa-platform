<template>
  <div class="doc-wrap">
    <div class="header-row">
      <h3>已上传文档列表</h3>
      <button class="btn-clear" @click="clearDb">清空全部知识库</button>
    </div>
    <div class="doc-card">
      <div v-if="loading">加载中...</div>
      <div v-else-if="docList.length === 0">暂无文档</div>
      <div v-else class="doc-item" v-for="item in docList" :key="item">
        📄 {{item}}
      </div>
      <div v-if="errMsg" class="err-text">{{errMsg}}</div>
    </div>
  </div>
</template>
<script setup>
import {ref, onMounted} from 'vue'
const docList = ref([])
const loading = ref(false)
const errMsg = ref('')

const loadDoc = async ()=>{
  loading.value = true
  errMsg.value = ''
  try{
    const res = await fetch("http://127.0.0.1:8000/doc/list")
    const json = await res.json()
    docList.value = json.data
  }catch(e){
    errMsg.value = "获取文档列表失败"
  }
  loading.value = false
}
const clearDb = async ()=>{
  if(!confirm("确定清空全部知识库？不可恢复！")) return
  await fetch("http://127.0.0.1:8000/doc/clear", {method:"DELETE"})
  await loadDoc()
}
onMounted(()=>loadDoc())
</script>
<style scoped>
.doc-wrap{padding:24px;}
.header-row{display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;}
.btn-clear{background:#dc2626;color:white;border:none;padding:6px 12px;border-radius:6px;cursor:pointer;}
.doc-card{border:1px solid #e5e7eb;border-radius:10px;padding:20px;min-height:120px;}
.doc-item{padding:6px 0;}
.err-text{color:#dc2626;margin-top:12px;}
</style>
