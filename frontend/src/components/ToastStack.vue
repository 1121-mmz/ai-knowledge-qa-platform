<script setup>
import { AlertCircle, CheckCircle2, Info, X } from '@lucide/vue'
import { dismissToast, toastState } from '../composables/useToast'

const icons = {
  success: CheckCircle2,
  error: AlertCircle,
  warning: AlertCircle,
  info: Info
}
</script>

<template>
  <div class="toast-stack" aria-live="polite" aria-atomic="true">
    <TransitionGroup name="toast">
      <div
        v-for="toast in toastState"
        :key="toast.id"
        class="toast"
        :class="`toast--${toast.type}`"
      >
        <component :is="icons[toast.type] || Info" :size="18" aria-hidden="true" />
        <span>{{ toast.message }}</span>
        <button class="icon-button toast__close" type="button" aria-label="关闭提示" @click="dismissToast(toast.id)">
          <X :size="16" />
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>
