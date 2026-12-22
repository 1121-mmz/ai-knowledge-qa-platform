<script setup>
import { useRouter } from 'vue-router'
import { Compass, House } from '@lucide/vue'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()

function goHome() {
  router.replace(auth.isAuthenticated ? '/' : '/login')
}
</script>

<template>
  <main class="not-found">
    <div class="not-found__card">
      <div class="not-found__icon" aria-hidden="true">
        <Compass :size="34" />
      </div>
      <p class="not-found__code">404</p>
      <h1 class="not-found__title">页面走丢了</h1>
      <p class="not-found__desc">你访问的页面不存在，或已被移动。请检查地址，或返回工作台继续。</p>
      <button class="btn btn--primary" type="button" @click="goHome">
        <House :size="16" aria-hidden="true" />
        返回工作台
      </button>
    </div>
  </main>
</template>

<style scoped>
.not-found {
  display: grid;
  min-height: 100svh;
  place-items: center;
  background: var(--bg);
  padding: 24px;
}

.not-found__card {
  width: min(100%, 440px);
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--surface);
  padding: 48px 36px;
  text-align: center;
}

.not-found__icon {
  display: grid;
  width: 68px;
  height: 68px;
  margin: 0 auto 20px;
  place-items: center;
  border: 1px solid var(--line-strong);
  border-radius: 50%;
  background: var(--sage-soft);
  color: var(--sage-bright);
}

.not-found__code {
  color: var(--sage-bright);
  font-family: var(--font-display);
  font-size: 14px;
  letter-spacing: 0.2em;
}

.not-found__title {
  margin-top: 6px;
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 30px;
  font-weight: 600;
}

.not-found__desc {
  margin: 14px 0 26px;
  color: var(--muted);
  font-size: 13px;
  line-height: 1.7;
}
</style>
