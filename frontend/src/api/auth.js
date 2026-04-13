import request from './request'

// 登录
export function login(data) {
  return request.post('/auth/login', data)
}

// 注册
export function register(data) {
  return request.post('/auth/register', data)
}

// 获取当前用户信息
export function getMe() {
  return request.get('/auth/me')
}

// 登出（清除 HttpOnly Cookie）
export function logout() {
  return request.post('/auth/logout')
}