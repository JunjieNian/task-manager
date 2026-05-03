  router.beforeEach((to, from, next) => {
    const authStore = useAuthStore()
    const isLogin = !!authStore.userInfo

    if (to.meta.requiresAuth && !isLogin) {
      next('/login')
    } else if (isLogin && (to.path === '/login' || to.path === '/register')) {
      next('/my-tasks')
    } else {
      next()
    }
  })

  export default router