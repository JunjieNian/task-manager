import request from './request'

/** 团队任务 REST 接口封装，路径与 api.md §Lab2 团队任务 一致。 */
export const teamTaskApi = {
  list: (teamId)                    => request.get(`/teams/${teamId}/tasks`),
  get: (teamId, taskId)             => request.get(`/teams/${teamId}/tasks/${taskId}`),
  create: (teamId, data)            => request.post(`/teams/${teamId}/tasks`, data),
  update: (teamId, taskId, data)    => request.put(`/teams/${teamId}/tasks/${taskId}`, data),
  patchStatus: (teamId, taskId, data) =>
    request.patch(`/teams/${teamId}/tasks/${taskId}/status`, data),
  remove: (teamId, taskId)          => request.delete(`/teams/${teamId}/tasks/${taskId}`)
}
