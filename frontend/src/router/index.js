// 路由导航守卫由 Member C (feature/frontend-auth) 补充
import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import LoginView from '@/views/LoginView.vue'
import RegisterView from '@/views/RegisterView.vue'

const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', component: LoginView },
  { path: '/register', component: RegisterView },
  {
    path: '/tasks',
    component: () => import('@/views/TaskListView.vue'), // 已改成正确文件名
    meta: { requiresAuth: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 导航守卫
router.beforeEach((to, from, next) => {
  const authStore = useAuthStore()
  const isLogin = !!authStore.token

  if (to.meta.requiresAuth && !isLogin) {
    next('/login')
  } else if (isLogin && (to.path === '/login' || to.path === '/register')) {
    next('/tasks')
  } else {
    next()
  }
})

export default router