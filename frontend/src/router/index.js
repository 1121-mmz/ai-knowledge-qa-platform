import { createRouter, createWebHistory } from 'vue-router'
import ChatPage from '../components/ChatPage.vue'
import DocList from '../components/DocList.vue'
import UploadPdf from '../components/UploadPdf.vue'

const routes = [
  {
    path: '/',
    name: 'chat',
    component: ChatPage
  },
  {
    path: '/upload',
    name: 'upload',
    component: UploadPdf
  },
  {
    path: '/doclist',
    name: 'doclist',
    component: DocList
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
