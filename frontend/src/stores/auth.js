import { defineStore } from 'pinia'
import { login, register, getMe, logout as logoutApi } from '@/api/auth'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    /** 当前用户信息；登录态以本字段为准（JWT 仅存 HttpOnly Cookie，不存 localStorage） */
    userInfo: null
  }),

  actions: {
    async login(userData) {
      const res = await login(userData)
      this.userInfo = res.data.user
    },

    async register(userData) {
      await register(userData)
    },

    /** 恢复会话：依赖 Cookie，无需本地 token */
    async fetchMe() {
      try {
        const res = await getMe()
        this.userInfo = res.data
      } catch {
        this.userInfo = null
      }
    },

    /** 登出：请求后端清除 HttpOnly Cookie，并清空本地用户状态 */
    async logout() {
      try {
        await logoutApi()
      } catch {
        /* 网络失败仍清空本地展示态 */
      }
      this.userInfo = null
    }
  }
})
