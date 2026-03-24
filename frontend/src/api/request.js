import axios from 'axios'

// 拦截器中的 token 注入与 401 处理由 Member C (feature/frontend-auth) 补充
const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

export default request
