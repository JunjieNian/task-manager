import request from './request'

// TODO: 由 Member C (feature/frontend-auth) 实现
export const authApi = {
  register: (data) => request.post('/auth/register', data),
  login: (data) => request.post('/auth/login', data),
  me: () => request.get('/auth/me')
}
