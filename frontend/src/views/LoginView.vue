<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowRight,
  BookOpen,
  CheckCircle2,
  Database,
  Eye,
  EyeOff,
  FileSearch,
  LoaderCircle,
  ShieldCheck,
  Sparkles
} from '@lucide/vue'
import { useAuthStore } from '../stores/auth'
import { roleLabel } from '../stores/app'
import { pushToast } from '../composables/useToast'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mode = ref('login')
const showPassword = ref(false)
const error = ref('')
const usernameInput = ref(null)
const form = reactive({
  username: '',
  password: '',
  realName: '',
  email: ''
})

const demoAccounts = [
  { label: '系统管理员', username: 'admin_demo', password: 'Admin@123', role: 'ADMIN' },
  { label: '知识库管理员', username: 'kbadmin_demo', password: 'KbAdmin@123', role: 'KB_ADMIN' },
  { label: '普通用户', username: 'user_demo', password: 'User@123', role: 'USER' }
]

const title = computed(() => (mode.value === 'login' ? '进入知识工作区' : '创建普通用户账号'))
const actionLabel = computed(() => (mode.value === 'login' ? '登录工作台' : '创建并登录'))

function fillDemo(account) {
  form.username = account.username
  form.password = account.password
  error.value = ''
}

function switchMode(nextMode) {
  mode.value = nextMode
  error.value = ''
}

function focusLogin() {
  usernameInput.value?.focus()
}

async function submit() {
  error.value = ''
  try {
    if (mode.value === 'login') {
      await auth.login({ username: form.username.trim(), password: form.password })
    } else {
      await auth.register({
        username: form.username.trim(),
        password: form.password,
        realName: form.realName.trim() || form.username.trim(),
        email: form.email.trim() || undefined
      })
    }
    pushToast(mode.value === 'login' ? '登录成功' : '账号创建成功', 'success')
    router.replace(String(route.query.redirect || '/'))
  } catch (err) {
    error.value = err.message || '操作失败，请稍后重试'
  }
}
</script>

<template>
  <a class="skip-link" href="#login-form">跳到登录表单</a>
  <main class="login-page">
    <section class="login-shell" aria-labelledby="login-heading">
    <div class="login-story">
      <div class="login-story__brand">
        <span class="login-story__mark" aria-hidden="true">
          <BookOpen :size="22" />
        </span>
        <span>
          <strong>AI 知识库</strong>
          <small>知识工作区</small>
        </span>
      </div>

      <div class="login-story__copy">
        <span class="eyebrow">课程知识库 · RAG 问答</span>
        <h1 id="login-heading">AI 知识库问答平台</h1>
        <p>
          上传并审核文档，再让检索增强生成在已发布内容中寻找答案。每个回答都带引用，没有依据时自动拒答。
        </p>
        <button class="btn btn--secondary login-story__action" type="button" @click="focusLogin">
          进入登录表单
          <ArrowRight :size="16" />
        </button>
      </div>

      <div class="retrieval-scene" aria-label="知识检索与引用回答示意">
        <div class="retrieval-scene__query">
          <FileSearch :size="18" aria-hidden="true" />
          <span>如何保证回答有依据？</span>
          <span class="mono">前三</span>
        </div>
        <div class="retrieval-scene__flow" aria-hidden="true">
          <span>已发布文档</span>
          <i></i>
          <span>向量召回</span>
          <i></i>
          <span>引用生成</span>
        </div>
        <div class="retrieval-scene__answer">
          <div class="retrieval-scene__answer-head">
            <Sparkles :size="16" aria-hidden="true" />
            <span>回答已生成</span>
            <span class="status-pill status-pill--success"><span class="status-pill__dot"></span>有依据</span>
          </div>
          <p>系统先检索已发布文档，再将命中的片段交给模型生成回答，并返回来源信息。</p>
          <div class="retrieval-scene__citations">
            <span><Database :size="13" /> 课程设计要求</span>
            <span><Database :size="13" /> RAG 基本原理</span>
          </div>
        </div>
      </div>

      <div class="login-facts" aria-label="平台特征">
        <div><strong>3</strong><span>类角色权限</span></div>
        <div><strong>15</strong><span>张业务表</span></div>
        <div><strong>前三</strong><span>分块引用</span></div>
        <div><strong>100%</strong><span>拒答可追溯</span></div>
      </div>
    </div>

    <div class="login-panel" id="login-form" aria-labelledby="login-form-heading">
      <div class="login-panel__inner">
        <div class="login-panel__mobile-brand">
          <span class="login-story__mark" aria-hidden="true"><BookOpen :size="20" /></span>
          <span>
            <strong>AI 知识库</strong>
            <small>知识工作区</small>
          </span>
        </div>
        <div class="login-panel__meta">
          <span class="login-panel__security"><ShieldCheck :size="15" /> JWT 安全会话</span>
          <span class="mono">v1.0</span>
        </div>

        <div class="segmented" role="tablist" aria-label="登录方式">
          <button
            type="button"
            :class="{ active: mode === 'login' }"
            role="tab"
            :aria-selected="mode === 'login'"
            @click="switchMode('login')"
          >
            登录
          </button>
          <button
            type="button"
            :class="{ active: mode === 'register' }"
            role="tab"
            :aria-selected="mode === 'register'"
            @click="switchMode('register')"
          >
            注册
          </button>
        </div>

        <div class="login-panel__head">
          <p class="login-panel__title" id="login-form-heading">{{ title }}</p>
          <p>{{ mode === 'login' ? '使用课程演示账号，或输入你的账号信息。' : '注册后默认获得普通用户角色。' }}</p>
        </div>

        <form class="login-form" @submit.prevent="submit">
          <label class="field">
            <span>用户名</span>
            <input
              ref="usernameInput"
              v-model="form.username"
              class="input"
              name="username"
              autocomplete="username"
              placeholder="请输入用户名"
              required
            />
          </label>

          <label v-if="mode === 'register'" class="field">
            <span>姓名</span>
            <input
              v-model="form.realName"
              class="input"
              name="realName"
              autocomplete="name"
              placeholder="用于界面显示"
            />
          </label>

          <label v-if="mode === 'register'" class="field">
            <span>邮箱</span>
            <input
              v-model="form.email"
              class="input"
              type="email"
              name="email"
              autocomplete="email"
              placeholder="name@example.com"
            />
          </label>

          <label class="field">
            <span>密码</span>
            <span class="password-field">
              <input
                v-model="form.password"
                class="input"
                :type="showPassword ? 'text' : 'password'"
                name="password"
                :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
                placeholder="请输入密码"
                required
              />
              <button
                class="icon-button password-field__toggle"
                type="button"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                @click="showPassword = !showPassword"
              >
                <EyeOff v-if="showPassword" :size="17" />
                <Eye v-else :size="17" />
              </button>
            </span>
          </label>

          <p v-if="error" class="form-message form-message--error" role="alert">{{ error }}</p>

          <button class="btn btn--primary btn--wide login-form__submit" type="submit" :disabled="auth.loading">
            <LoaderCircle v-if="auth.loading" class="spin" :size="17" />
            {{ auth.loading ? '正在验证' : actionLabel }}
            <ArrowRight v-if="!auth.loading" :size="16" />
          </button>
        </form>

        <div v-if="mode === 'login'" class="demo-accounts">
          <div class="demo-accounts__head">
            <span>课程演示账号</span>
            <span class="muted">点击填入表单</span>
          </div>
          <button
            v-for="account in demoAccounts"
            :key="account.username"
            class="demo-account"
            type="button"
            @click="fillDemo(account)"
          >
            <span class="demo-account__icon" aria-hidden="true">
              <CheckCircle2 :size="16" />
            </span>
            <span>
              <strong>{{ account.label }}</strong>
              <small>{{ account.username }}</small>
            </span>
            <span class="mono demo-account__role">{{ roleLabel(account.role) }}</span>
          </button>
        </div>
      </div>
    </div>
    </section>
  </main>
</template>

<style scoped>
.login-page {
  min-height: 100svh;
  background: var(--bg);
}

.login-shell {
  display: grid;
  min-height: 100svh;
  grid-template-columns: minmax(0, 1.18fr) minmax(420px, 0.82fr);
}

.login-story {
  position: relative;
  display: flex;
  min-height: 100svh;
  flex-direction: column;
  justify-content: space-between;
  gap: 32px;
  overflow: hidden;
  border-right: 1px solid var(--line);
  padding: clamp(28px, 4vw, 56px);
  background:
    linear-gradient(rgba(255, 255, 255, 0.025) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.025) 1px, transparent 1px),
    var(--bg-deep);
  background-size: 56px 56px;
}

.login-story::after {
  position: absolute;
  inset: auto 0 0 0;
  height: 1px;
  background: var(--line);
  content: "";
}

.login-story__brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.login-story__mark {
  display: grid;
  width: 42px;
  height: 42px;
  place-items: center;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  background: var(--sage);
  color: var(--sage-ink);
}

.login-story__brand span:last-child {
  display: flex;
  flex-direction: column;
}

.login-story__brand strong {
  font-family: var(--font-display);
  font-size: 17px;
  font-weight: 600;
}

.login-story__brand small {
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 9px;
}

.login-story__copy {
  max-width: 680px;
  margin: auto 0 0;
}

.login-story__copy h1 {
  max-width: 620px;
  font-size: clamp(44px, 5.1vw, 76px);
  line-height: 1.04;
  animation: enter-copy 700ms var(--ease) both;
}

.login-story__copy p {
  max-width: 590px;
  margin-top: 20px;
  color: var(--muted-strong);
  font-size: 16px;
  line-height: 1.75;
  animation: enter-copy 700ms 80ms var(--ease) both;
}

.login-story__action {
  align-self: flex-start;
  margin-top: 20px;
  animation: enter-copy 700ms 120ms var(--ease) both;
}

.retrieval-scene {
  width: min(100%, 650px);
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  background: rgba(38, 38, 38, 0.92);
  animation: enter-copy 700ms 160ms var(--ease) both;
}

.retrieval-scene__query {
  display: flex;
  min-height: 50px;
  align-items: center;
  gap: 10px;
  border-bottom: 1px solid var(--line);
  padding: 0 16px;
  color: var(--ink-soft);
}

.retrieval-scene__query span:nth-child(2) {
  flex: 1;
}

.retrieval-scene__query span:last-child {
  color: var(--sage-bright);
  font-size: 11px;
}

.retrieval-scene__flow {
  display: grid;
  grid-template-columns: auto 1fr auto 1fr auto;
  align-items: center;
  gap: 10px;
  padding: 13px 16px;
  color: var(--muted);
  font-size: 10px;
}

.retrieval-scene__flow i {
  height: 1px;
  background: var(--line-strong);
}

.retrieval-scene__flow i::after {
  display: block;
  width: 5px;
  height: 5px;
  margin-top: -2px;
  margin-left: auto;
  border-top: 1px solid var(--sage);
  border-right: 1px solid var(--sage);
  content: "";
  transform: rotate(45deg);
}

.retrieval-scene__answer {
  margin: 0 16px 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: #20201f;
  padding: 14px;
}

.retrieval-scene__answer-head {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--sage-bright);
  font-size: 11px;
}

.retrieval-scene__answer-head .status-pill {
  margin-left: auto;
}

.retrieval-scene__answer p {
  margin-top: 10px;
  color: var(--ink-soft);
  line-height: 1.65;
}

.retrieval-scene__citations {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 12px;
}

.retrieval-scene__citations span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid var(--line);
  border-radius: 999px;
  padding: 4px 8px;
  color: var(--muted-strong);
  font-size: 10px;
}

.login-facts {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border-top: 1px solid var(--line);
  padding-top: 18px;
}

.login-facts div {
  display: flex;
  flex-direction: column;
  gap: 3px;
  border-right: 1px solid var(--line);
  padding-left: 16px;
}

.login-facts div:first-child {
  padding-left: 0;
}

.login-facts div:last-child {
  border-right: 0;
}

.login-facts strong {
  color: var(--sage-bright);
  font-family: var(--font-display);
  font-size: 21px;
  font-weight: 500;
}

.login-facts span {
  color: var(--muted);
  font-size: 10px;
}

.login-panel {
  display: flex;
  min-height: 100svh;
  align-items: center;
  justify-content: center;
  padding: 32px;
  background: var(--bg);
}

.login-panel__inner {
  width: min(100%, 420px);
  animation: enter-panel 600ms 120ms var(--ease) both;
}

.login-panel__meta,
.demo-accounts__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.login-panel__mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 24px;
}

.login-panel__mobile-brand > span:last-child {
  display: flex;
  flex-direction: column;
}

.login-panel__mobile-brand strong {
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 600;
}

.login-panel__mobile-brand small {
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 9px;
}

.login-panel__meta {
  margin-bottom: 30px;
  color: var(--muted);
  font-size: 10px;
}

.login-panel__security {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.segmented {
  display: grid;
  width: 100%;
  grid-template-columns: 1fr 1fr;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: var(--surface);
  padding: 3px;
}

.segmented button {
  min-height: 34px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--muted);
  cursor: pointer;
  transition: background 150ms var(--ease), color 150ms var(--ease);
}

.segmented button.active {
  background: var(--surface-raised);
  color: var(--ink);
}

.login-panel__head {
  margin: 28px 0 22px;
}

.login-panel__title {
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 25px;
  font-weight: 500;
  line-height: 1.2;
}

.login-panel__head p {
  margin-top: 8px;
  color: var(--muted);
  font-size: 12px;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.password-field {
  position: relative;
  display: block;
}

.password-field .input {
  padding-right: 46px;
}

.password-field__toggle {
  position: absolute;
  top: 3px;
  right: 3px;
  width: 36px;
  height: 36px;
}

.login-form__submit {
  min-height: 46px;
  margin-top: 4px;
}

.spin {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.demo-accounts {
  display: flex;
  flex-direction: column;
  gap: 7px;
  margin-top: 28px;
  border-top: 1px solid var(--line);
  padding-top: 20px;
}

.demo-accounts__head {
  margin-bottom: 4px;
  color: var(--muted-strong);
  font-size: 11px;
}

.demo-account {
  display: flex;
  min-height: 48px;
  align-items: center;
  gap: 10px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: transparent;
  padding: 0 12px;
  color: var(--ink-soft);
  text-align: left;
  cursor: pointer;
  transition: background 150ms var(--ease), border-color 150ms var(--ease), transform 150ms var(--ease);
}

.demo-account:hover {
  border-color: var(--line-strong);
  background: var(--surface);
  transform: translateY(-1px);
}

.demo-account__icon {
  display: grid;
  width: 28px;
  height: 28px;
  place-items: center;
  border-radius: 50%;
  background: var(--sage-soft);
  color: var(--sage-bright);
}

.demo-account > span:nth-child(2) {
  display: flex;
  flex: 1;
  flex-direction: column;
}

.demo-account strong {
  font-size: 12px;
  font-weight: 500;
}

.demo-account small {
  color: var(--muted);
  font-size: 10px;
}

.demo-account__role {
  color: var(--muted);
  font-size: 9px;
}

@keyframes enter-copy {
  from {
    opacity: 0;
    transform: translateY(14px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes enter-panel {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 1040px) {
  .login-shell {
    grid-template-columns: minmax(0, 1fr) minmax(380px, 0.9fr);
  }

  .login-story {
    padding: 32px;
  }

  .login-story__copy h1 {
    font-size: 48px;
  }
}

@media (max-width: 820px) {
  .login-shell {
    display: flex;
    flex-direction: column;
  }

  .login-story {
    min-height: auto;
    gap: 28px;
    border-right: 0;
    border-bottom: 1px solid var(--line);
    padding: 26px 20px 30px;
  }

  .login-story__copy {
    margin-top: 18px;
  }

  .login-story__copy h1 {
    font-size: 38px;
  }

  .login-story__copy p {
    font-size: 14px;
  }

  .retrieval-scene {
    width: 100%;
  }

  .login-facts {
    grid-template-columns: 1fr 1fr;
    gap: 14px 0;
  }

  .login-facts div:nth-child(2) {
    border-right: 0;
  }

  .login-panel {
    order: -1;
    min-height: auto;
    padding: 28px 20px 48px;
  }

  .login-panel__mobile-brand {
    display: flex;
  }

  .login-facts div {
    padding-left: 0;
  }
}

@media (max-width: 480px) {
  .login-story__copy h1 {
    font-size: 34px;
  }

  .retrieval-scene__flow {
    grid-template-columns: 1fr;
    gap: 6px;
  }

  .retrieval-scene__flow i {
    display: none;
  }

  .login-panel {
    padding-right: 16px;
    padding-left: 16px;
  }
}
</style>
