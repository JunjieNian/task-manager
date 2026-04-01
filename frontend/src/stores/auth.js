import { defineStore } from 'pinia'
import { login, register, getMe } from '@/api/auth'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    userInfo: null
  }),

  actions: {
    // 登录
    async login(userData) {
      const res = await login(userData)
      this.token = res.data.token
      localStorage.setItem('token', this.token)
      await this.fetchMe()
    },

    // 注册
    async register(userData) {
      await register(userData)
    },

    // 获取用户信息
    async fetchMe() {
      if (!this.token) return
      const res = await getMe()
      this.userInfo = res.data
    },

    // 退出登录
    logout() {
      this.token = ''
      this.userInfo = null
      localStorage.removeItem('token')
    }
  }
})