import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000,
  // JWT 使用 HttpOnly Cookie（与后端 Set-Cookie 一致），禁止在 localStorage/sessionStorage 存 token（G.WST.01）
  withCredentials: true
})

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
      const { code, message } = responseData

      if (err.response?.status === 401 || code === 40100) {
        import('@/stores/auth').then(({ useAuthStore }) => {
          void useAuthStore().logout()
        })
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
