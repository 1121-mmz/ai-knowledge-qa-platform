<script setup>
import { onMounted, reactive, ref } from 'vue'
import {
  ChevronLeft,
  ChevronRight,
  RefreshCw,
  Search,
  ShieldCheck,
  UserCheck,
  UserRound,
  UserX
} from '@lucide/vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { formatDate, roleLabel } from '../utils/format'
import EmptyState from '../components/EmptyState.vue'
import PageHeader from '../components/PageHeader.vue'

const loading = ref(true)
const users = ref([])
const total = ref(0)
const pages = ref(0)
const actionLoading = ref('')
const filters = reactive({
  keyword: '',
  page: 1,
  size: 20
})

async function loadUsers() {
  loading.value = true
  try {
    const result = await api.listUsers(filters)
    users.value = result?.records || []
    total.value = Number(result?.total || 0)
    pages.value = Number(result?.pages || 0)
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    loading.value = false
  }
}

function search() {
  filters.page = 1
  loadUsers()
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > pages.value) return
  filters.page = nextPage
  loadUsers()
}

async function toggleStatus(user) {
  const nextStatus = Number(user.status) === 1 ? 0 : 1
  if (!window.confirm(`确定${nextStatus ? '启用' : '停用'}用户“${user.username}”吗？`)) return
  actionLoading.value = String(user.userId)
  try {
    await api.updateUserStatus(user.userId, nextStatus)
    user.status = nextStatus
    pushToast(nextStatus ? '用户已启用' : '用户已停用', 'success')
  } catch (error) {
    pushToast(error.message, 'error')
  } finally {
    actionLoading.value = ''
  }
}

onMounted(loadUsers)
</script>

<template>
  <div class="users-page">
    <PageHeader
      eyebrow="Access control"
      title="用户管理"
      description="查看账号角色与启停状态。角色变更接口已预留，答辩演示以登录和越权拦截为主。"
    >
      <template #actions>
        <button class="btn btn--secondary" type="button" :disabled="loading" @click="loadUsers">
          <RefreshCw :size="15" />
          刷新用户
        </button>
      </template>
    </PageHeader>

    <section class="surface user-toolbar">
      <div class="search-box">
        <Search :size="17" aria-hidden="true" />
        <label class="sr-only" for="user-search">搜索用户</label>
        <input
          id="user-search"
          v-model="filters.keyword"
          class="input"
          placeholder="按用户名或姓名搜索"
          @keydown.enter="search"
        />
      </div>
      <button class="btn btn--primary btn--compact" type="button" @click="search">搜索用户</button>
    </section>

    <section class="surface user-table">
      <div class="user-table__head">
        <div>
          <h2>平台账号</h2>
          <p>共 {{ total }} 个用户</p>
        </div>
        <span class="mono muted">{{ filters.page }} / {{ pages || 1 }}</span>
      </div>

      <div v-if="loading" class="user-loading">
        <div class="loading-line"></div>
        <span class="muted">正在读取用户</span>
      </div>

      <div v-else-if="users.length" class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>用户</th>
              <th>角色</th>
              <th>联系方式</th>
              <th>创建时间</th>
              <th>状态</th>
              <th><span class="sr-only">操作</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="user in users" :key="user.userId">
              <td>
                <div class="user-cell">
                  <span class="user-cell__avatar">{{ (user.realName || user.username).slice(0, 1) }}</span>
                  <div>
                    <strong>{{ user.realName || user.username }}</strong>
                    <span>@{{ user.username }} · #{{ user.userId }}</span>
                  </div>
                </div>
              </td>
              <td>
                <div class="role-list">
                  <span v-for="role in user.roles || []" :key="role" class="role-chip">
                    <ShieldCheck :size="12" />
                    {{ roleLabel(role) }}
                  </span>
                </div>
              </td>
              <td>
                <div class="contact-cell">
                  <span>{{ user.email || '未填写邮箱' }}</span>
                  <small>{{ user.phone || '未填写手机号' }}</small>
                </div>
              </td>
              <td>{{ formatDate(user.createdAt, { withTime: false }) }}</td>
              <td>
                <span class="status-pill" :class="user.status === 1 ? 'status-pill--success' : 'status-pill--danger'">
                  <span class="status-pill__dot"></span>
                  {{ user.status === 1 ? '启用' : '停用' }}
                </span>
              </td>
              <td>
                <button
                  class="btn btn--compact"
                  :class="user.status === 1 ? 'btn--danger' : 'btn--secondary'"
                  type="button"
                  :disabled="actionLoading === String(user.userId)"
                  @click="toggleStatus(user)"
                >
                  <UserCheck v-if="user.status !== 1" :size="14" />
                  <UserX v-else :size="14" />
                  {{ user.status === 1 ? '停用' : '启用' }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="!loading && users.length" class="user-card-list">
        <article v-for="user in users" :key="user.userId" class="user-mobile-card">
          <div class="user-mobile-card__head">
            <div class="user-cell">
              <span class="user-cell__avatar">{{ (user.realName || user.username).slice(0, 1) }}</span>
              <div>
                <strong>{{ user.realName || user.username }}</strong>
                <span>@{{ user.username }} · #{{ user.userId }}</span>
              </div>
            </div>
            <span class="status-pill" :class="user.status === 1 ? 'status-pill--success' : 'status-pill--danger'">
              <span class="status-pill__dot"></span>
              {{ user.status === 1 ? '启用' : '停用' }}
            </span>
          </div>
          <div class="role-list">
            <span v-for="role in user.roles || []" :key="role" class="role-chip">
              <ShieldCheck :size="12" />
              {{ roleLabel(role) }}
            </span>
          </div>
          <div class="user-mobile-card__meta">
            <span>{{ user.email || '未填写邮箱' }}</span>
            <span>{{ formatDate(user.createdAt, { withTime: false }) }}</span>
          </div>
          <button
            class="btn btn--compact"
            :class="user.status === 1 ? 'btn--danger' : 'btn--secondary'"
            type="button"
            :disabled="actionLoading === String(user.userId)"
            @click="toggleStatus(user)"
          >
            <UserCheck v-if="user.status !== 1" :size="14" />
            <UserX v-else :size="14" />
            {{ user.status === 1 ? '停用账号' : '启用账号' }}
          </button>
        </article>
      </div>

      <EmptyState
        v-else
        title="没有匹配用户"
        description="调整用户名或姓名关键词后重新搜索。"
      />

      <footer v-if="total > 0" class="pagination">
        <span class="pagination__label">第 {{ filters.page }} 页，共 {{ pages }} 页</span>
        <button class="icon-button" type="button" aria-label="上一页" :disabled="filters.page <= 1" @click="changePage(filters.page - 1)">
          <ChevronLeft :size="17" />
        </button>
        <button class="icon-button" type="button" aria-label="下一页" :disabled="filters.page >= pages" @click="changePage(filters.page + 1)">
          <ChevronRight :size="17" />
        </button>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.user-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 14px;
}

.user-table {
  margin-top: 16px;
  overflow: hidden;
  min-width: 0;
  max-width: 100%;
}

.user-table__head {
  display: flex;
  min-height: 66px;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid var(--line);
  padding: 0 18px;
}

.user-table__head h2 {
  font-size: 17px;
}

.user-table__head p {
  margin-top: 2px;
  color: var(--muted);
  font-size: 10px;
}

.user-loading {
  display: flex;
  min-height: 240px;
  flex-direction: column;
  justify-content: center;
  gap: 12px;
  padding: 24px;
}

.user-table .data-table {
  min-width: 920px;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 9px;
}

.user-cell__avatar {
  display: grid;
  width: 32px;
  height: 32px;
  flex: 0 0 32px;
  place-items: center;
  border: 1px solid var(--line);
  border-radius: 50%;
  background: var(--surface-raised);
  color: var(--sage-bright);
  font-size: 11px;
  font-weight: 600;
}

.user-cell strong,
.user-cell span {
  display: block;
}

.user-cell strong {
  font-size: 11px;
  font-weight: 500;
}

.user-cell span {
  margin-top: 2px;
  color: var(--muted);
  font-size: 9px;
}

.role-list {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.role-chip {
  display: inline-flex;
  min-height: 24px;
  align-items: center;
  gap: 4px;
  border: 1px solid var(--line);
  border-radius: 999px;
  padding: 0 7px;
  color: var(--muted-strong);
  font-size: 9px;
}

.contact-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 10px;
}

.contact-cell small {
  color: var(--muted);
  font-size: 9px;
}

.user-card-list {
  display: none;
}

@media (max-width: 1180px) {
  .user-table .table-wrap {
    display: none;
  }

  .user-card-list {
    display: flex;
    flex-direction: column;
  }

  .user-mobile-card {
    display: flex;
    flex-direction: column;
    gap: 10px;
    border-bottom: 1px solid var(--line);
    padding: 14px 16px;
  }

  .user-mobile-card__head {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 12px;
  }

  .user-mobile-card__meta {
    display: flex;
    flex-wrap: wrap;
    justify-content: space-between;
    gap: 6px;
    color: var(--muted);
    font-size: 10px;
  }

  .user-mobile-card > .btn {
    align-self: flex-start;
  }
}

@media (max-width: 520px) {
  .user-toolbar > .btn {
    width: 100%;
  }
}
</style>
