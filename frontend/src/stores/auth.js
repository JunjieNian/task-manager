import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

// TODO: 由 Member C (feature/frontend-auth) 实现完整逻辑
export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('lab1_token') || '')
  const user = ref(null)

  const isLoggedIn = computed(() => !!token.value)

  return { token, user, isLoggedIn }
})
