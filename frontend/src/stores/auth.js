import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { api } from '../api/client'

const TOKEN_KEY = 'kbqa_token'
const USER_KEY = 'kbqa_user'

function readUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const user = ref(readUser())
  const loading = ref(false)

  const isAuthenticated = computed(() => Boolean(token.value))
  const roles = computed(() => user.value?.roles || [])
  const displayName = computed(() => user.value?.realName || user.value?.username || '知识库用户')
  const initials = computed(() => displayName.value.slice(0, 1).toUpperCase())
  const isAdmin = computed(() => roles.value.includes('ADMIN'))
  const canManage = computed(() => roles.value.includes('ADMIN') || roles.value.includes('KB_ADMIN'))

  function persist(payload) {
    token.value = payload.token
    user.value = {
      userId: payload.userId,
      username: payload.username,
      realName: payload.realName,
      roles: payload.roles || []
    }
    localStorage.setItem(TOKEN_KEY, token.value)
    localStorage.setItem(USER_KEY, JSON.stringify(user.value))
  }

  async function login(credentials) {
    loading.value = true
    try {
      const payload = await api.login(credentials)
      persist(payload)
      return payload
    } finally {
      loading.value = false
    }
  }

  async function register(payload) {
    loading.value = true
    try {
      const result = await api.register(payload)
      persist(result)
      return result
    } finally {
      loading.value = false
    }
  }

  async function refreshProfile() {
    const profile = await api.me()
    user.value = {
      userId: profile.userId,
      username: profile.username,
      realName: profile.realName,
      roles: profile.roles || []
    }
    localStorage.setItem(USER_KEY, JSON.stringify(user.value))
    return profile
  }

  function clearSession() {
    token.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  return {
    token,
    user,
    loading,
    isAuthenticated,
    roles,
    displayName,
    initials,
    isAdmin,
    canManage,
    login,
    register,
    refreshProfile,
    clearSession
  }
})
