<script setup>
import { FileQuestion } from '@lucide/vue'

defineProps({
  title: { type: String, default: '暂无数据' },
  description: { type: String, default: '当前视图还没有可展示的内容。' }
})
</script>

<template>
  <div class="empty-state">
    <span class="empty-state__icon" aria-hidden="true">
      <slot name="icon">
        <FileQuestion :size="24" />
      </slot>
    </span>
    <h3>{{ title }}</h3>
    <p>{{ description }}</p>
    <div v-if="$slots.default" class="empty-state__action">
      <slot />
    </div>
  </div>
</template>
