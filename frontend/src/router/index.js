  import { createRouter, createWebHistory } from 'vue-router'
  import { useAuthStore } from '@/stores/auth'
  import LoginView from '@/views/LoginView.vue'
  import RegisterView from '@/views/RegisterView.vue'

  const routes = [
    { path: '/', redirect: '/login' },
    { path: '/login', name: 'Login', component: LoginView },
    { path: '/register', name: 'Register', component: RegisterView },
    {
      path: '/tasks',
      name: 'TaskList',
      component: () => import('@/views/TaskListView.vue'),
      meta: { requiresAuth: true }
    },
    {
      path: '/tasks/create',
      name: 'TaskCreate',
      component: () => import('@/views/TaskEditView.vue'),
      meta: { requiresAuth: true }
    },
    {
      path: '/tasks/:id',
      name: 'TaskDetail',
      component: () => import('@/views/TaskDetailView.vue'),
      meta: { requiresAuth: true }
    },
    {
      path: '/tasks/:id/edit',
      name: 'TaskEdit',
      component: () => import('@/views/TaskEditView.vue'),
      meta: { requiresAuth: true }
    },
    // --- Lab2 新增路由 ---
    {
      path: '/teams',
      name: 'MyTeams',
      component: () => import('@/views/MyTeamsView.vue'),
      meta: { requiresAuth: true }
    },
    {
      path: '/teams/:id',
      name: 'TeamSpace',
      component: () => import('@/views/TeamSpaceView.vue'),
      meta: { requiresAuth: true }
    },
    {
      path: '/my-tasks',
      name: 'MyTask',
      component: () => import('@/views/MyTaskView.vue'),
      meta: { requiresAuth: true }
    }
  ]

  const router = createRouter({
    history: createWebHistory(),
    routes
  })
/*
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
*/
  export default router