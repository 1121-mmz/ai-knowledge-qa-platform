const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://127.0.0.1:8080/api'
const TOKEN_KEY = 'kbqa_token'

export class ApiError extends Error {
  constructor(message, code, status, details) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.details = details
  }
}

function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem('kbqa_user')
  window.dispatchEvent(new CustomEvent('kbqa:unauthorized'))
}

async function request(path, options = {}) {
  const {
    method = 'GET',
    body,
    headers = {},
    auth = true,
    signal,
    raw = false
  } = options
  const finalHeaders = { Accept: 'application/json', ...headers }
  const token = getToken()

  if (auth && token) finalHeaders.Authorization = `Bearer ${token}`
  let payload = body
  if (body && !(body instanceof FormData)) {
    finalHeaders['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  let response
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers: finalHeaders,
      body: payload,
      signal
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError('无法连接后端服务，请检查 Spring Boot 是否已启动', 0, 0)
  }

  let result = null
  const contentType = response.headers.get('content-type') || ''
  if (contentType.includes('application/json')) {
    result = await response.json().catch(() => null)
  }

  if (response.status === 401) {
    clearSession()
    throw new ApiError(result?.message || '登录状态已失效', result?.code, 401, result?.data)
  }

  if (!response.ok || (result && result.code !== 0)) {
    throw new ApiError(
      result?.message || `请求失败（${response.status}）`,
      result?.code || response.status,
      response.status,
      result?.data
    )
  }
  return raw ? result : result?.data
}

export const api = {
  baseUrl: API_BASE_URL,
  health: () => request('/health', { auth: false }),
  login: (credentials) => request('/auth/login', { method: 'POST', body: credentials, auth: false }),
  register: (payload) => request('/auth/register', { method: 'POST', body: payload, auth: false }),
  me: () => request('/auth/me'),
  listKnowledgeBases: () => request('/kbs'),
  listCategories: (kbId) => request(`/categories?kbId=${encodeURIComponent(kbId)}`),
  listTags: () => request('/tags'),
  listDocuments: (params = {}) => {
    const query = new URLSearchParams()
    Object.entries(params).forEach(([key, value]) => {
      if (value !== '' && value !== null && value !== undefined) query.set(key, value)
    })
    return request(`/documents?${query.toString()}`)
  },
  getDocument: (docId) => request(`/documents/${docId}`),
  getDocumentChunks: (docId) => request(`/documents/${docId}/chunks`),
  uploadDocument: (formData) => request('/documents/upload', { method: 'POST', body: formData }),
  reviewDocument: (docId, payload) =>
    request(`/documents/${docId}/review`, { method: 'POST', body: payload }),
  archiveDocument: (docId) => request(`/documents/${docId}/archive`, { method: 'POST' }),
  submitDocumentReview: (docId) => request(`/documents/${docId}/submit-review`, { method: 'POST' }),
  listSessions: () => request('/sessions'),
  createSession: (payload) => request('/sessions', { method: 'POST', body: payload }),
  getMessages: (sessionId) => request(`/sessions/${sessionId}/messages`),
  deleteSession: (sessionId) => request(`/sessions/${sessionId}`, { method: 'DELETE' }),
  ask: (payload) => request('/chat/ask', { method: 'POST', body: payload }),
  sendFeedback: (payload) => request('/feedback', { method: 'POST', body: payload }),
  statsOverview: () => request('/stats/overview'),
  dailyAsks: (days = 7) => request(`/stats/daily-asks?days=${days}`),
  documentStatus: () => request('/stats/document-status'),
  manualTransfers: (page = 1, size = 8) =>
    request(`/chat/manual-transfers?page=${page}&size=${size}`),
  listUsers: (params = {}) => {
    const query = new URLSearchParams(params)
    return request(`/users?${query.toString()}`)
  },
  updateUserStatus: (userId, status) =>
    request(`/users/${userId}/status`, { method: 'PUT', body: { status } }),
  listRoles: () => request('/roles')
}
