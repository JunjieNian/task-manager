import request from './request'

/** 团队 REST 接口封装，路径与 api.md §Lab2 团队基础 + 成员管理 一致。 */
export const teamApi = {
  list: ()                          => request.get('/teams'),
  create: (data)                    => request.post('/teams', data),
  get: (teamId)                     => request.get(`/teams/${teamId}`),
  listMembers: (teamId)             => request.get(`/teams/${teamId}/members`),
  addMember: (teamId, data)         => request.post(`/teams/${teamId}/members`, data),
  updateMemberRole: (teamId, userId, data) =>
    request.put(`/teams/${teamId}/members/${userId}/role`, data),
  removeMember: (teamId, userId) =>
    request.delete(`/teams/${teamId}/members/${userId}`)
}
