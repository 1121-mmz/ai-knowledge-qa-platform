<script setup>
import { computed } from 'vue'

const props = defineProps({
  status: { type: [Number, String], default: 0 }
})

const statusMap = {
  0: { label: '草稿', tone: 'neutral' },
  1: { label: '已发布', tone: 'success' },
  2: { label: '处理中', tone: 'info' },
  3: { label: '处理失败', tone: 'danger' },
  4: { label: '待审核', tone: 'warning' },
  5: { label: '已归档', tone: 'neutral' }
}

const meta = computed(() => statusMap[Number(props.status)] || { label: '未知', tone: 'neutral' })
</script>

<template>
  <span class="status-pill" :class="`status-pill--${meta.tone}`">
    <span class="status-pill__dot" aria-hidden="true"></span>
    {{ meta.label }}
  </span>
</template>
