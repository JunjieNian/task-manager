import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import router from '@/router'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

// 请求拦截器：注入token
request.interceptors.request.use(
  config => {
    const authStore = useAuthStore()
    if (authStore.token) {
      config.headers.Authorization = `Bearer ${authStore.token}`
    }
    return config
  },
  err => Promise.reject(err)
)

// 响应拦截器
request.interceptors.response.use(
  res => {
    const { code, message } = res.data
    if (code !== 0) {
      ElMessage.error(message || '请求失败')
      return Promise.reject(res.data)
    }
    return res.data
  },
  err => {
    const responseData = err.response?.data

    if (responseData && typeof responseData === 'object' && 'code' in responseData) {
      const authStore = useAuthStore()
      const { code, message } = responseData

      if (err.response?.status === 401 || code === 40100) {
        authStore.logout()
        router.push('/login')
        ElMessage.error(message || '登录已过期，请重新登录')
      } else {
        ElMessage.error(message || '请求失败')
      }

      return Promise.reject(responseData)
    }

    return Promise.reject(err)
  }
)

export default request
