<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  BarChart3,
  BookOpen,
  CheckCircle2,
  ChevronRight,
  CircleAlert,
  FileText,
  LayoutDashboard,
  LibraryBig,
  LogOut,
  Menu,
  MessageSquareText,
  PanelLeftClose,
  PanelLeftOpen,
  ShieldCheck,
  UploadCloud,
  UsersRound,
  X
} from '@lucide/vue'
import { api } from '../api/client'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mobileOpen = ref(false)
const collapsed = ref(false)
const health = ref({ database: 'CHECKING', rag: 'CHECKING' })

const navGroups = computed(() => [
  {
    label: '知识工作区',
    items: [
      { label: '工作台', to: '/', icon: LayoutDashboard },
      { label: '智能问答', to: '/chat', icon: MessageSquareText },
      { label: '文档库', to: '/documents', icon: LibraryBig }
    ]
  },
  {
    label: '内容管理',
    items: [
      auth.canManage && { label: '上传文档', to: '/documents/upload', icon: UploadCloud },
      auth.canManage && { label: '审核中心', to: '/review', icon: CheckCircle2 }
    ].filter(Boolean)
  },
  {
    label: '平台治理',
    items: [
      auth.canManage && { label: '运营统计', to: '/stats', icon: BarChart3 },
      auth.isAdmin && { label: '用户管理', to: '/users', icon: UsersRound }
    ].filter(Boolean)
  }
])

const pageTitle = computed(() => route.meta.title || '知识工作区')
const healthLabel = computed(() => {
  if (health.value.database === 'UP' && health.value.rag === 'UP') return '服务在线'
  if (health.value.database === 'DOWN') return '数据库离线'
  if (health.value.rag === 'DOWN') return 'RAG 离线'
  return '连接中'
})
const healthTone = computed(() => {
  if (health.value.database === 'UP' && health.value.rag === 'UP') return 'success'
  if (health.value.database === 'DOWN') return 'danger'
  return 'warning'
})

async function loadHealth() {
  try {
    const result = await api.health()
    health.value = {
      database: result.database,
      rag: result.rag
    }
  } catch {
    health.value = { database: 'DOWN', rag: 'DOWN' }
  }
}

function logout() {
  auth.clearSession()
  router.replace('/login')
}

watch(
  () => route.fullPath,
  () => {
    mobileOpen.value = false
  }
)

onMounted(() => {
  loadHealth()
  window.setInterval(loadHealth, 60000)
})
</script>

<template>
  <div class="app-shell" :class="{ 'is-collapsed': collapsed }">
    <a class="skip-link" href="#main-content">跳到主要内容</a>

    <aside class="sidebar" :class="{ 'is-open': mobileOpen }" aria-label="主导航">
      <div class="sidebar__brand">
        <RouterLink to="/" class="brand-mark" aria-label="返回工作台">
          <span class="brand-mark__icon" aria-hidden="true">
            <BookOpen :size="20" />
          </span>
          <span class="brand-mark__copy">
            <strong>AI 知识库</strong>
            <small>knowledge workspace</small>
          </span>
        </RouterLink>
        <button
          class="icon-button sidebar__mobile-close"
          type="button"
          aria-label="关闭导航"
          @click="mobileOpen = false"
        >
          <X :size="18" />
        </button>
      </div>

      <nav class="sidebar__nav">
        <section v-for="group in navGroups" :key="group.label" class="nav-group">
          <p v-if="group.items.length" class="nav-group__label">{{ group.label }}</p>
          <RouterLink
            v-for="item in group.items"
            :key="item.to"
            :to="item.to"
            class="nav-item"
            :aria-label="item.label"
          >
            <component :is="item.icon" :size="18" aria-hidden="true" />
            <span>{{ item.label }}</span>
            <ChevronRight class="nav-item__chevron" :size="15" aria-hidden="true" />
          </RouterLink>
        </section>
      </nav>

      <div class="sidebar__footer">
        <div class="workspace-health">
          <span class="workspace-health__dot" :class="`is-${healthTone}`"></span>
          <div>
            <strong>{{ healthLabel }}</strong>
            <span>MySQL 8.0 · RAG 服务</span>
          </div>
        </div>
        <div class="user-card">
          <span class="user-card__avatar">{{ auth.initials }}</span>
          <div class="user-card__copy">
            <strong>{{ auth.displayName }}</strong>
            <span>{{ auth.roles.join(' · ') || 'USER' }}</span>
          </div>
          <button class="icon-button" type="button" aria-label="退出登录" @click="logout">
            <LogOut :size="17" />
          </button>
        </div>
      </div>
    </aside>

    <div v-if="mobileOpen" class="sidebar-backdrop" @click="mobileOpen = false"></div>

    <section class="app-main">
      <header class="topbar">
        <div class="topbar__left">
          <button
            class="icon-button topbar__menu"
            type="button"
            aria-label="打开导航"
            :aria-expanded="mobileOpen"
            @click="mobileOpen = true"
          >
            <Menu :size="20" />
          </button>
          <button
            class="icon-button topbar__collapse"
            type="button"
            :aria-label="collapsed ? '展开侧栏' : '收起侧栏'"
            @click="collapsed = !collapsed"
          >
            <PanelLeftOpen v-if="collapsed" :size="18" />
            <PanelLeftClose v-else :size="18" />
          </button>
          <div class="topbar__context">
            <span>知识工作区</span>
            <ChevronRight :size="14" aria-hidden="true" />
            <strong>{{ pageTitle }}</strong>
          </div>
        </div>
        <div class="topbar__right">
          <span class="system-pill" :class="`system-pill--${healthTone}`">
            <span class="status-pill__dot" aria-hidden="true"></span>
            {{ healthLabel }}
          </span>
          <RouterLink v-if="auth.canManage" to="/documents/upload" class="btn btn--secondary btn--compact">
            <UploadCloud :size="16" aria-hidden="true" />
            上传文档
          </RouterLink>
          <span class="topbar__avatar" :title="auth.displayName">{{ auth.initials }}</span>
        </div>
      </header>

      <main id="main-content" class="app-content">
        <slot />
      </main>
    </section>
  </div>
</template>
