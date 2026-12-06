<template>
  <div class="layout">
    <!-- 顶部导航栏 -->
    <header class="nav-bar">
      <router-link to="/">聊天问答</router-link>
      <router-link to="/upload">上传PDF</router-link>
      <router-link to="/doclist">文档列表</router-link>
    </header>
    <!-- 子页面出口（ChatPage / DocList / UploadPdf） -->
    <main class="page-container">
      <router-view />
    </main>
  </div>
</template>

<script setup>
</script>

<style scoped>
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}
.nav-bar {
  display: flex;
  gap: 24px;
  padding:14px 24px;
  background: #2b77e7;
}
.nav-bar a {
  color: #fff;
  text-decoration: none;
  font-size:16px;
}
.nav-bar a.router-link-active {
  text-decoration: underline;
}
.page-container {
  flex:1;
  padding:16px;
}
</style>
