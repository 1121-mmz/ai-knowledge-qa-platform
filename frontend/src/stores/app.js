import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'

const SIDEBAR_KEY = 'kbqa_sidebar_collapsed'
const LOCALE_KEY = 'kbqa_locale'

// 角色字典：把后端角色编码映射为中文展示名（全局字典，供各页面复用）
export const ROLE_LABELS = {
  ADMIN: '系统管理员',
  KB_ADMIN: '知识库管理员',
  USER: '普通用户'
}

// 独立函数：供非组件上下文（如静态配置）直接调用，无需实例化 store
export function roleLabel(code) {
  return ROLE_LABELS[code] || code
}

function readFlag(key, fallback = false) {
  try {
    const raw = localStorage.getItem(key)
    return raw === null ? fallback : raw === 'true'
  } catch {
    return fallback
  }
}

/**
 * 应用级全局状态（第二个 Pinia store）
 * 与 auth（登录态）职责分离：这里只放 UI 状态与字典数据。
 * - sidebarCollapsed：侧栏收起状态，localStorage 持久化，刷新后保持
 * - locale：界面语言，默认简体中文
 * - health：后端健康探测结果，供布局与页面共享
 * - roleLabel / roleLabels：角色编码 → 中文名，避免各页面重复硬编码
 */
export const useAppStore = defineStore('app', () => {
  const sidebarCollapsed = ref(readFlag(SIDEBAR_KEY, false))
  const locale = ref(localStorage.getItem(LOCALE_KEY) || 'zh-CN')
  const health = ref({ database: 'CHECKING', rag: 'CHECKING' })

  const isChinese = computed(() => locale.value === 'zh-CN')

  function roleLabel(code) {
    return ROLE_LABELS[code] || code
  }

  function roleLabels(codes = []) {
    return codes.map((code) => roleLabel(code))
  }

  function toggleSidebar() {
    sidebarCollapsed.value = !sidebarCollapsed.value
  }

  function setHealth(next) {
    health.value = { ...health.value, ...next }
  }

  function setLocale(value) {
    locale.value = value
  }

  // 持久化：只存轻量 UI 偏好，不存任何登录/敏感信息
  watch(sidebarCollapsed, (value) => {
    try {
      localStorage.setItem(SIDEBAR_KEY, String(value))
    } catch {
      /* 隐私模式下 localStorage 不可写，忽略即可 */
    }
  })
  watch(locale, (value) => {
    try {
      localStorage.setItem(LOCALE_KEY, value)
    } catch {
      /* 同上 */
    }
  })

  return {
    sidebarCollapsed,
    locale,
    health,
    isChinese,
    roleLabel,
    roleLabels,
    toggleSidebar,
    setHealth,
    setLocale
  }
})
