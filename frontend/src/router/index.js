import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/',
    name: 'dashboard',
    component: () => import('../views/DashboardView.vue'),
    meta: { title: '工作台' }
  },
  {
    path: '/chat',
    name: 'chat',
    component: () => import('../views/ChatView.vue'),
    meta: { title: '智能问答' }
  },
  {
    path: '/documents',
    name: 'documents',
    component: () => import('../views/DocumentsView.vue'),
    meta: { title: '文档库' }
  },
  {
    path: '/documents/upload',
    name: 'upload',
    component: () => import('../views/UploadView.vue'),
    meta: { title: '上传文档', roles: ['ADMIN', 'KB_ADMIN'] }
  },
  {
    path: '/review',
    name: 'review',
    component: () => import('../views/ReviewView.vue'),
    meta: { title: '审核中心', roles: ['ADMIN', 'KB_ADMIN'] }
  },
  {
    path: '/stats',
    name: 'stats',
    component: () => import('../views/StatsView.vue'),
    meta: { title: '运营统计', roles: ['ADMIN', 'KB_ADMIN'] }
  },
  {
    path: '/users',
    name: 'users',
    component: () => import('../views/UsersView.vue'),
    meta: { title: '用户管理', roles: ['ADMIN'] }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('../views/NotFound.vue'),
    meta: { public: true, title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

function readSession() {
  try {
    return {
      token: localStorage.getItem('kbqa_token'),
      user: JSON.parse(localStorage.getItem('kbqa_user') || 'null')
    }
  } catch {
    return { token: null, user: null }
  }
}

router.beforeEach((to) => {
  const { token, user } = readSession()
  if (to.meta.public) {
    if (token && to.name === 'login') return { name: 'dashboard' }
    return true
  }
  if (!token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  const allowedRoles = to.meta.roles
  if (Array.isArray(allowedRoles) && !allowedRoles.some((role) => user?.roles?.includes(role))) {
    return { name: 'dashboard' }
  }
  return true
})

export default router
