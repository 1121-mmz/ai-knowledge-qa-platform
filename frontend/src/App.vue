<script setup>
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppShell from './layouts/AppShell.vue'
import ToastStack from './components/ToastStack.vue'
import { useAuthStore } from './stores/auth'
import { pushToast } from './composables/useToast'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const isPublicPage = computed(() => Boolean(route.meta.public))

function handleUnauthorized() {
  auth.clearSession()
  pushToast('登录状态已失效，请重新登录', 'warning')
  if (route.path !== '/login') {
    router.replace({ name: 'login', query: { redirect: route.fullPath } })
  }
}

onMounted(() => window.addEventListener('kbqa:unauthorized', handleUnauthorized))
onBeforeUnmount(() => window.removeEventListener('kbqa:unauthorized', handleUnauthorized))
</script>

<template>
  <RouterView v-if="isPublicPage" />
  <AppShell v-else>
    <RouterView />
  </AppShell>
  <ToastStack />
</template>
